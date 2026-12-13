#!/usr/bin/env bash
# Back up the Larder Lists server: the database and uploads (pb_data) and .env (API key),
# in one encrypted archive, optionally copied to a cloud folder with rclone.
#
#   sudo ./backup.sh
#
# Settings (environment variables):
#   PASSPHRASE_FILE  file holding the encryption passphrase (default /root/.config/larder-backup/passphrase)
#   BACKUP_DIR       where archives are kept locally (default /var/backups/larder)
#   RCLONE_REMOTE    where to copy them, e.g. nextcloud:Backups/larder (default: don't copy)
#   RCLONE_CONFIG    rclone's config file, if not root's own
#   KEEP_DAYS        how long to keep archives, locally and remotely (default 14)
#
# Larder is stopped for a second or two while pb_data is copied, so the database is consistent.
# Phones queue any changes made meanwhile and send them when it's back.
#
# Restore: gpg -d larder-DATE.tar.gz.gpg | tar -xz   (then put pb_data and .env back in server/)

set -euo pipefail
cd "$(dirname "$(readlink -f "$0")")"

PASSPHRASE_FILE="${PASSPHRASE_FILE:-/root/.config/larder-backup/passphrase}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/larder}"
KEEP_DAYS="${KEEP_DAYS:-14}"
RCLONE_REMOTE="${RCLONE_REMOTE:-}"

[[ $EUID -eq 0 ]] || { echo "Run this with sudo (pb_data belongs to the container)."; exit 2; }
[[ -s "$PASSPHRASE_FILE" ]] || { echo "No passphrase in $PASSPHRASE_FILE. See server/README.md, Backups."; exit 2; }
for tool in tar gpg docker; do
    command -v "$tool" >/dev/null || { echo "Please install $tool first."; exit 2; }
done
if [[ -n "$RCLONE_REMOTE" ]]; then
    command -v rclone >/dev/null || { echo "RCLONE_REMOTE is set but rclone isn't installed."; exit 2; }
fi

stamp=$(date +%Y-%m-%d-%H%M)
work=$(mktemp -d)
mkdir -p "$BACKUP_DIR"
chmod 700 "$BACKUP_DIR"

restart() { docker compose start larder >/dev/null 2>&1 || true; }
trap 'restart; rm -rf "$work"' EXIT

echo "Pausing Larder to copy its data..."
docker compose stop larder >/dev/null
tar -czf "$work/larder-$stamp.tar.gz" pb_data $( [[ -f .env ]] && echo .env )
docker compose start larder >/dev/null
echo "Larder is running again."

out="$BACKUP_DIR/larder-$stamp.tar.gz.gpg"
gpg --batch --yes --quiet --pinentry-mode loopback --passphrase-file "$PASSPHRASE_FILE" \
    --symmetric --cipher-algo AES256 -o "$out" "$work/larder-$stamp.tar.gz"
chmod 600 "$out"
echo "Encrypted backup: $out ($(du -h "$out" | cut -f1))"

find "$BACKUP_DIR" -name 'larder-*.tar.gz.gpg' -mtime +"$KEEP_DAYS" -delete

if [[ -n "$RCLONE_REMOTE" ]]; then
    rclone copy "$out" "$RCLONE_REMOTE"
    rclone delete "$RCLONE_REMOTE" --min-age "${KEEP_DAYS}d" --include 'larder-*.tar.gz.gpg'
    echo "Copied to $RCLONE_REMOTE"
fi
