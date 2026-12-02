# Backup and restore

Your data never leaves the phone, and there is no cloud backup. To switch phones or protect against loss, use a backup file.

## Manual backup

More → Backup → **Back up**. Choose a password (at least 6 characters, and keep it safe: it cannot be recovered) and a location. The file is encrypted with AES-256-GCM, key derived with PBKDF2-HMAC-SHA256 (600,000 rounds).

## Restore

More → Backup → **Restore**, pick the file, enter the password. **All current data is replaced.** The whole file is checked before anything is overwritten; a wrong password or invalid file changes nothing. Older backups still load.

## Automatic weekly backup

More → Backup → **Automatic backup**: choose a password and a folder once (for example on the SD card). Adebt saves an encrypted backup every week and keeps the last four. If the folder cannot be reached you get a notification; choose the folder again. Only a key derived from the password is stored, protected by the Android Keystore.

## Moving between builds

GitHub/Obtainium and F-Droid builds use different signing keys. Create a backup, uninstall, install the other build, restore.
