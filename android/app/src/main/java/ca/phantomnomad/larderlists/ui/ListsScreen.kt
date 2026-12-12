package ca.phantomnomad.larderlists.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import ca.phantomnomad.larderlists.R
import ca.phantomnomad.larderlists.data.LarderData
import ca.phantomnomad.larderlists.data.ListType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsScreen(
    data: LarderData,
    onOpen: (String) -> Unit,
    onCreate: (String, ListType) -> Unit,
    onAccount: () -> Unit,
) {
    var showNewList by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Larder Lists") },
                actions = {
                    IconButton(onClick = onAccount) {
                        Icon(painterResource(R.drawable.ic_account), contentDescription = "Account and sync")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showNewList = true }) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "New list")
            }
        },
    ) { padding ->
        if (data.lists.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Start your first list", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showNewList = true }) { Text("Create list") }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(data.lists.sortedBy { it.createdAt }, key = { it.id }) { list ->
                    val topLevel = data.items.filter { it.listId == list.id && it.parentId == null }
                    val left = topLevel.count { !it.done }
                    val summary = when {
                        topLevel.isEmpty() -> "Empty"
                        left == 0 -> "All bought"
                        else -> "$left to buy"
                    }
                    ListItem(
                        headlineContent = { Text(list.name) },
                        supportingContent = { Text("${list.type.label()} · $summary") },
                        modifier = Modifier.clickable { onOpen(list.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showNewList) {
        NewListDialog(
            onDismiss = { showNewList = false },
            onCreate = { name, type ->
                showNewList = false
                onCreate(name, type)
            },
        )
    }
}

fun ListType.label(): String = when (this) {
    ListType.GROCERY -> "Grocery"
    ListType.GIFT -> "Gifts"
    ListType.GENERAL -> "General"
}

@Composable
private fun NewListDialog(onDismiss: () -> Unit, onCreate: (String, ListType) -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ListType.GROCERY) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New list") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    placeholder = { Text("Groceries") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                ListType.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = type == option, onClick = { type = option }, role = Role.RadioButton)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = type == option, onClick = null)
                        Spacer(Modifier.width(12.dp))
                        Text(option.label())
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (name.isNotBlank()) onCreate(name, type) }) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
