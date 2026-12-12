package ca.phantomnomad.larderlists.data

import android.content.Context
import ca.phantomnomad.larderlists.domain.nameKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Holds all lists in memory and saves them to a JSON file in the app's private storage.
 *
 * Temporary: this will be replaced by a Room database plus server sync. Keeping the same
 * function names here means the screens won't need to change much when that happens.
 */
class LarderStore private constructor(private val file: File) {

    private val _data = MutableStateFlow(load())
    val data: StateFlow<LarderData> = _data.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var saveJob: Job? = null
    private val writeLock = Any()

    // ---- Lists -------------------------------------------------------------

    /** Creates a list and returns its id. Grocery lists start grouped by aisle. */
    fun createList(name: String, type: ListType): String {
        val list = ShoppingList(
            id = Ids.newId(),
            name = name.trim(),
            type = type,
            groupByCategory = type == ListType.GROCERY,
            createdAt = System.currentTimeMillis(),
        )
        mutate { it.copy(lists = it.lists + list) }
        return list.id
    }

    fun deleteList(listId: String) = mutate { d ->
        d.copy(
            lists = d.lists.filterNot { it.id == listId },
            items = d.items.filterNot { it.listId == listId },
        )
    }

    fun setGroupByCategory(listId: String, grouped: Boolean) = mutate { d ->
        d.copy(lists = d.lists.map { if (it.id == listId) it.copy(groupByCategory = grouped) else it })
    }

    // ---- Items -------------------------------------------------------------

    /** Adds an item (parentId == null) or a sub-item. Blank names are ignored. */
    fun addItem(listId: String, parentId: String?, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        mutate { d ->
            val siblings = d.items.filter { it.listId == listId && it.parentId == parentId }
            val item = Item(
                id = Ids.newId(),
                listId = listId,
                parentId = parentId,
                name = clean,
                // Sub-items always sit under their parent's category, so only top-level items look it up.
                categoryId = if (parentId == null) d.itemMemory[nameKey(clean)] else null,
                sortOrder = (siblings.maxOfOrNull { it.sortOrder } ?: 0L) + 1,
            )
            // A new, unbought sub-item means the parent is no longer fully bought.
            val items = if (parentId == null) d.items else d.items.map {
                if (it.id == parentId) it.copy(done = false) else it
            }
            d.copy(items = items + item)
        }
    }

    /** Saves edited items, replacing the stored copies with the same ids. */
    fun replaceItems(updated: List<Item>) {
        if (updated.isEmpty()) return
        val byId = updated.associateBy { it.id }
        mutate { d -> d.copy(items = d.items.map { byId[it.id] ?: it }) }
    }

    /** Saves an edited item and remembers its category for next time. */
    fun updateItem(item: Item) = mutate { d ->
        val memory = if (item.parentId != null) d.itemMemory else {
            val key = nameKey(item.name)
            if (item.categoryId != null) d.itemMemory + (key to item.categoryId) else d.itemMemory - key
        }
        d.copy(items = d.items.map { if (it.id == item.id) item else it }, itemMemory = memory)
    }

    /** Deletes an item and its sub-items. Returns what was removed, for Undo. */
    fun deleteItem(itemId: String): List<Item> {
        val current = _data.value
        val removed = current.items.filter { it.id == itemId || it.parentId == itemId }
        if (removed.isEmpty()) return removed
        mutate { d -> d.copy(items = syncParents(d.items - removed.toSet())) }
        return removed
    }

    /** Removes every bought item and bought sub-item in a list. Returns what was removed, for Undo. */
    fun clearDone(listId: String): List<Item> {
        val items = _data.value.items.filter { it.listId == listId }
        val doneParents = items.filter { it.parentId == null && it.done }.map { it.id }.toSet()
        val removed = items.filter { it.done || it.parentId in doneParents }
        if (removed.isEmpty()) return removed
        mutate { d -> d.copy(items = syncParents(d.items - removed.toSet())) }
        return removed
    }

    /** Puts back items removed by deleteItem or clearDone. */
    fun restoreItems(items: List<Item>) {
        if (items.isEmpty()) return
        mutate { d ->
            val existing = d.items.map { it.id }.toSet()
            d.copy(items = syncParents(d.items + items.filterNot { it.id in existing }))
        }
    }

    /** After sub-items change, make each parent's done flag match "all its sub-items are done". */
    private fun syncParents(items: List<Item>): List<Item> {
        val children = items.filter { it.parentId != null }.groupBy { it.parentId }
        return items.map { item ->
            val kids = children[item.id]
            if (item.parentId == null && !kids.isNullOrEmpty()) item.copy(done = kids.all { it.done }) else item
        }
    }

    // ---- Saving ------------------------------------------------------------

    private fun mutate(change: (LarderData) -> LarderData) {
        _data.update(change)
        scheduleSave()
    }

    /** Waits a moment so a burst of changes (typing several sub-items) becomes one write. */
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(300)
            write(_data.value)
        }
    }

    /** Writes immediately. Called when the app goes into the background. */
    fun flush() {
        saveJob?.cancel()
        write(_data.value)
    }

    private fun write(d: LarderData) {
        synchronized(writeLock) {
            // Write to a temp file, then rename, so a crash mid-write can't leave a half-written file.
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(toJson(d).toString())
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }

    private fun load(): LarderData {
        if (!file.exists()) return freshData()
        return try {
            fromJson(JSONObject(file.readText()))
        } catch (e: Exception) {
            // Keep the unreadable file for troubleshooting rather than silently losing it.
            file.copyTo(File(file.parentFile, "larder-unreadable-${System.currentTimeMillis()}.json"), overwrite = true)
            freshData()
        }
    }

    private fun freshData() = LarderData(
        categories = DEFAULT_CATEGORIES.mapIndexed { i, name -> Category(Ids.newId(), name, (i + 1) * 10) },
    )

    companion object {
        private const val FORMAT_VERSION = 1

        @Volatile
        private var instance: LarderStore? = null

        fun get(context: Context): LarderStore = instance ?: synchronized(this) {
            instance ?: LarderStore(File(context.applicationContext.filesDir, "larder.json")).also { instance = it }
        }

        private fun toJson(d: LarderData): JSONObject = JSONObject().apply {
            put("version", FORMAT_VERSION)
            put("lists", JSONArray().apply {
                d.lists.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("name", l.name)
                        put("type", l.type.name)
                        put("groupByCategory", l.groupByCategory)
                        put("createdAt", l.createdAt)
                    })
                }
            })
            put("categories", JSONArray().apply {
                d.categories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("sortOrder", c.sortOrder)
                    })
                }
            })
            put("items", JSONArray().apply {
                d.items.forEach { i ->
                    put(JSONObject().apply {
                        put("id", i.id)
                        put("listId", i.listId)
                        put("parentId", i.parentId ?: JSONObject.NULL)
                        put("name", i.name)
                        put("categoryId", i.categoryId ?: JSONObject.NULL)
                        put("quantity", i.quantity)
                        put("note", i.note)
                        put("done", i.done)
                        put("sortOrder", i.sortOrder)
                    })
                }
            })
            put("itemMemory", JSONObject().apply {
                d.itemMemory.forEach { (k, v) -> put(k, v) }
            })
        }

        private fun fromJson(o: JSONObject): LarderData {
            fun JSONObject.nullableString(key: String): String? =
                if (!has(key) || isNull(key)) null else getString(key)

            val lists = o.optJSONArray("lists").objects().map { l ->
                ShoppingList(
                    id = l.getString("id"),
                    name = l.getString("name"),
                    type = runCatching { ListType.valueOf(l.getString("type")) }.getOrDefault(ListType.GENERAL),
                    groupByCategory = l.optBoolean("groupByCategory", true),
                    createdAt = l.optLong("createdAt", 0L),
                )
            }
            val categories = o.optJSONArray("categories").objects().map { c ->
                Category(c.getString("id"), c.getString("name"), c.optInt("sortOrder", 0))
            }
            val items = o.optJSONArray("items").objects().map { i ->
                Item(
                    id = i.getString("id"),
                    listId = i.getString("listId"),
                    parentId = i.nullableString("parentId"),
                    name = i.getString("name"),
                    categoryId = i.nullableString("categoryId"),
                    quantity = i.optString("quantity", ""),
                    note = i.optString("note", ""),
                    done = i.optBoolean("done", false),
                    sortOrder = i.optLong("sortOrder", 0L),
                )
            }
            val memory = mutableMapOf<String, String>()
            o.optJSONObject("itemMemory")?.let { m ->
                m.keys().forEach { k -> memory[k] = m.getString(k) }
            }
            return LarderData(lists, categories, items, memory)
        }

        private fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
    }
}
