# Changelog

## 1.0.2
- Fixed: holding an NFC tag against the phone booked the debt several times per second. A tag now books once per tap, with a 10-second cooldown per tag.
- Fixed: a freshly written NFC tag no longer books a debt immediately.
- Fixed: the "Write NFC tag" dialog now notices when NFC is switched on.

## 1.0.1
- New: "Write NFC tag" entry at the top of the More screen, including person selection.
- New: visible "Write NFC tag" button on every person's page.

## 1.0.0
- First release: quick debt entry (person + amount, optional reason and due date with reminder)
- Overview ring and per-person progress bars with animations, light and dark mode
- Partial payments applied FIFO, manual check-off, archive, review (30 days to all time) and timeline
- NFC tags that book a debt on scan, even when the app is closed, with undo
- German and English, following the phone's language
- Encrypted database, no internet permission, password-encrypted backup file
