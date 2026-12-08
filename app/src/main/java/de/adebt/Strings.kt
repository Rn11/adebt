package de.adebt


/** All UI texts. Language follows the setting, else the system; unsupported languages fall back to English. */
val L: Strings get() = stringsFor(appLocale().language)

/** App languages with their native names, sorted by number of speakers worldwide. */
val Languages = listOf(
    "en" to "English", "zh" to "中文（简体）", "hi" to "हिन्दी", "es" to "Español", "ar" to "العربية",
    "fr" to "Français", "bn" to "বাংলা", "pt" to "Português", "ru" to "Русский", "id" to "Bahasa Indonesia",
    "ur" to "اردو", "de" to "Deutsch", "ja" to "日本語",
)

/** Android reports Indonesian as the legacy code "in". */
fun normalizeLanguage(code: String) = if (code == "in") "id" else code

fun stringsFor(language: String): Strings = when (normalizeLanguage(language)) {
    "de" -> De; "zh" -> Zh; "hi" -> Hi; "es" -> Es; "ar" -> Ar; "fr" -> Fr; "bn" -> Bn
    "pt" -> Pt; "ru" -> Ru; "id" -> Id; "ur" -> Ur; "ja" -> Ja
    else -> En
}

interface Strings {
    val datePattern: String; val shortDatePattern: String
    val today: String; val yesterday: String; val tomorrow: String
    fun overdueSince(d: String): String; fun dueOn(d: String): String
    fun added(amount: String, name: String): String
    fun nfcBooked(amount: String, name: String): String
    fun paymentBooked(amount: String): String
    val undo: String; val markedDone: String; val entryDeleted: String
    fun deleted(name: String): String
    val backupSaved: String; fun backupFailed(m: String?): String; val backupRestored: String; val restoreFailed: String
    val wrongPassword: String; val badFile: String; fun nameTaken(name: String): String
    val tagReadOnly: String; val tagTooSmall: String; val tagUnsupported: String; val tagWriteFailed: String
    val channelName: String; val channelDesc: String; fun dueNotif(name: String, amount: String): String; val dueNotifText: String
    val dueNotifOpen: String
    val navHome: String; val navTimeline: String; val navMore: String; val newDebt: String
    val homeSubtitle: String; val noDebts: String; val noDebtsText: String
    fun openCount(n: Int): String; val settledSection: String; val openTotal: String
    fun atPersons(n: Int): String; val allSettled: String; fun openItems(n: Int): String
    fun repaidOf(pct: Int, total: String): String
    val more: String; val archive: String; val archiveSub: String; val backup: String; val backupText: String
    val save: String; val load: String; val privacy: String
    val noInternet: String; val noInternetText: String; val encrypted: String; val encryptedText: String
    val noGoogle: String; val noGoogleText: String; val nfcInfo: String; val openSource: String
    val encryptBackup: String; val encryptBackupText: String; val loadBackup: String; val loadBackupText: String
    val backupFileName: String
    val back: String; val archiveEmpty: String; val archiveEmptyText: String
    val writeTag: String; val writeTagSub: String; val rename: String; val deletePerson: String; val stillOpen: String
    fun credit(a: String): String; val payment: String; val debt: String
    val tabOpen: String; val tabReview: String; val tabHistory: String
    val noOpenItems: String; fun owesNothing(name: String): String; fun doneCount(n: Int): String
    val hide: String; val show: String; val noEntries: String
    fun deletePersonQ(name: String): String; val deletePersonText: String; val delete: String
    val deleteEntryQ: String; fun willBeRemoved(what: String): String; val deleteEntry: String
    val editEntry: String; val editEntryTitle: String; val entryUpdated: String
    val noReason: String; fun doneOn(d: String): String; fun paidOf(paid: String, total: String): String
    val r30: String; val r3m: String; val r6m: String; val r12m: String; val rAll: String
    val cumulative: String; val created: String; val repaid: String; val open: String
    fun entriesInRange(n: Int): String; val avg: String
    val whoOwes: String; val amount: String; val reasonOpt: String
    fun entryDate(d: String): String
    fun dueAt(d: String): String; val dueAndReminder: String; val remove: String; fun saveAmount(a: String): String
    val apply: String; val cancel: String; val saveBtn: String
    val recordPayment: String; val fifoHint: String; fun atMostOpen(a: String): String; fun all(a: String): String; val settle: String
    val noNfc: String; fun nfcHint(name: String): String; val amountPerScan: String; val nfcOff: String
    val holdTag: String; val tagWritten: String; val close: String
    val password: String; val min6: String; val repeat: String; val next: String
    val timelineTitle: String; val timelineSub: String; val nothingYet: String; val nothingYetText: String
    val debtWord: String; fun stillOpenAmount(a: String): String; val openWord: String
    fun hasPaid(name: String): String; val paymentReceived: String; val fifoApplied: String
    fun itemDone(what: String): String; val itemWord: String; val manuallyChecked: String
    val quickAdd: String; val remind: String; val shareVia: String
    fun remindText(first: String, total: String, items: List<Pair<String, String>>): String
    val security: String; val appLock: String; val appLockText: String; val appLockUnavailable: String
    val locked: String; val lockedText: String; val unlock: String; val unlockTitle: String
    val widget: String; val widgetText: String
    val settings: String; val appearance: String; val themeAuto: String; val themeLight: String; val themeDark: String
    val currency: String; fun currencyAuto(code: String): String; val currencyText: String
    val language: String; val languageAuto: String
    val reminders: String; fun remindersAt(time: String): String
    val hideAmounts: String; val hideAmountsText: String; val tapToShow: String
    val screenshotBlock: String; val screenshotBlockText: String; val screenshotBlockLocked: String; val viaNfc: String
    val autoBackup: String; val autoBackupOff: String; fun autoBackupOn(last: String?): String; val autoBackupFailed: String
    val autoBackupNotifTitle: String; val autoBackupNotifText: String
    fun overdueNotif(name: String, amount: String): String; val overdueNotifText: String; val remindTomorrow: String
    val searchNames: String; val noMatch: String
    val shareImage: String; val imageOpenItems: String; val imagePayments: String; fun imageAsOf(d: String): String; fun imageMore(n: Int): String
    val repeatMonthly: String; fun repeatsOn(day: String): String; val stopRepeat: String; val repeatStopped: String; val monthly: String
    val profilePicture: String
}

object De : Strings {
    override val datePattern = "d. MMM yyyy"; override val shortDatePattern = "d. MMM"
    override val today = "Heute"; override val yesterday = "Gestern"; override val tomorrow = "Morgen"
    override fun overdueSince(d: String) = "überfällig seit $d"; override fun dueOn(d: String) = "fällig $d"
    override fun added(amount: String, name: String) = "$amount für $name erfasst"
    override fun nfcBooked(amount: String, name: String) = "NFC: $amount für $name gebucht"
    override fun paymentBooked(amount: String) = "Zahlung über $amount verrechnet"
    override val undo = "Rückgängig"; override val markedDone = "Als erledigt markiert"; override val entryDeleted = "Eintrag gelöscht"
    override fun deleted(name: String) = "$name gelöscht"
    override val backupSaved = "Sicherung gespeichert"; override fun backupFailed(m: String?) = "Sicherung fehlgeschlagen" + (m?.let { ": $it" } ?: "")
    override val backupRestored = "Sicherung wiederhergestellt"; override val restoreFailed = "Wiederherstellen fehlgeschlagen"
    override val wrongPassword = "Falsches Passwort"; override val badFile = "Keine gültige Adebt-Sicherung"
    override fun nameTaken(name: String) = "„$name“ gibt es schon"
    override val tagReadOnly = "Dieser Tag ist schreibgeschützt."; override val tagTooSmall = "Der Tag hat zu wenig Speicher."
    override val tagUnsupported = "Dieser Tag-Typ wird nicht unterstützt."; override val tagWriteFailed = "Schreiben fehlgeschlagen. Tag ruhig halten und erneut versuchen."
    override val channelName = "Fälligkeiten"; override val channelDesc = "Erinnerung, wenn eine Schuld fällig wird"
    override fun dueNotif(name: String, amount: String) = "$name: $amount fällig"; override val dueNotifText = "Heute ist eine Schuld fällig."
    override val dueNotifOpen = "Öffne Adebt, um sie zu sehen."
    override val navHome = "Übersicht"; override val navTimeline = "Verlauf"; override val navMore = "Mehr"; override val newDebt = "Neue Schuld"
    override val homeSubtitle = "Wer dir noch etwas schuldet"; override val noDebts = "Noch keine Schulden"
    override val noDebtsText = "Tippe auf „Neue Schuld“, um den ersten Eintrag in Sekunden zu erfassen."
    override fun openCount(n: Int) = "Offen · ${n.num()}"; override val settledSection = "Beglichen"; override val openTotal = "Offen gesamt"
    override fun atPersons(n: Int) = when (n) { 0 -> "alles beglichen"; 1 -> "bei 1 Person"; else -> "bei ${n.num()} Personen" }
    override val allSettled = "Alles beglichen"; override fun openItems(n: Int) = if (n == 1) "1 offener Posten" else "${n.num()} offene Posten"
    override fun repaidOf(pct: Int, total: String) = "${pct.percent()} von $total zurückgezahlt"
    override val more = "Mehr"; override val archive = "Archiv"; override val archiveSub = "Alle erledigten Schulden"; override val backup = "Sicherung"
    override val backupText = "Deine Daten verlassen nie das Gerät. Für einen Handywechsel kannst du eine passwortgeschützte Sicherungsdatei erstellen und z. B. auf einen USB-Stick kopieren."
    override val save = "Sichern"; override val load = "Laden"; override val privacy = "Datenschutz"
    override val noInternet = "Kein Internet"; override val noInternetText = "Die App hat keine Internet-Berechtigung."
    override val encrypted = "Verschlüsselt"; override val encryptedText = "Datenbank mit SQLCipher (AES-256), Schlüssel im Android-Keystore."
    override val noGoogle = "Kein Google-Backup"; override val noGoogleText = "Keine Google-Dienste, kein automatisches Cloud-Backup."
    override val nfcInfo = "Tags beschreibst du unter Mehr → „NFC-Tag beschreiben“ oder auf der Seite einer Person."; override val openSource = "quelloffen"
    override val encryptBackup = "Sicherung verschlüsseln"; override val encryptBackupText = "Ohne dieses Passwort lässt sich die Sicherung nicht öffnen. Bitte gut merken."
    override val loadBackup = "Sicherung laden"; override val loadBackupText = "Achtung: Alle aktuellen Daten werden durch die Sicherung ersetzt."
    override val backupFileName = "adebt-sicherung"
    override val back = "Zurück"; override val archiveEmpty = "Archiv ist leer"; override val archiveEmptyText = "Erledigte Schulden landen automatisch hier."
    override val writeTag = "NFC-Tag beschreiben"; override val writeTagSub = "Tag scannen = Schuld sofort gebucht"; override val rename = "Umbenennen"; override val deletePerson = "Person löschen"; override val stillOpen = "noch offen"
    override fun credit(a: String) = "Guthaben: $a"; override val payment = "Zahlung"; override val debt = "Schuld"
    override val tabOpen = "Offen"; override val tabReview = "Rückblick"; override val tabHistory = "Verlauf"
    override val noOpenItems = "Keine offenen Posten"; override fun owesNothing(name: String) = "$name schuldet dir gerade nichts."
    override fun doneCount(n: Int) = "Erledigt · ${n.num()}"
    override val hide = "Ausblenden"; override val show = "Anzeigen"; override val noEntries = "Noch keine Einträge."
    override fun deletePersonQ(name: String) = "$name löschen?"; override val deletePersonText = "Alle Schulden und Zahlungen dieser Person werden endgültig entfernt."
    override val delete = "Löschen"; override val deleteEntryQ = "Eintrag löschen?"; override val deleteEntry = "Eintrag löschen"; override fun willBeRemoved(what: String) = "$what wird entfernt."
    override val editEntry = "Bearbeiten"; override val editEntryTitle = "Eintrag bearbeiten"; override val entryUpdated = "Änderung gespeichert"
    override val noReason = "Ohne Grund"; override fun doneOn(d: String) = "erledigt $d"; override fun paidOf(paid: String, total: String) = "$paid von $total bezahlt"
    override val r30 = "30 Tage"; override val r3m = "3 Monate"; override val r6m = "6 Monate"; override val r12m = "12 Monate"; override val rAll = "Gesamt"
    override val cumulative = "Kumulierte Schulden"; override val created = "Entstanden"; override val repaid = "Beglichen"; override val open = "Offen"
    override fun entriesInRange(n: Int) = "${n.num()} Einträge im Zeitraum"; override val avg = "Ø"
    override val whoOwes = "Wer schuldet dir etwas?"; override val amount = "Betrag"; override val reasonOpt = "Grund (optional)"
    override fun entryDate(d: String) = "Datum: $d"
    override fun dueAt(d: String) = "Fällig am $d"; override val dueAndReminder = "Fälligkeit & Erinnerung"; override val remove = "Entfernen"
    override fun saveAmount(a: String) = "$a speichern"; override val apply = "Übernehmen"; override val cancel = "Abbrechen"; override val saveBtn = "Speichern"
    override val recordPayment = "Zahlung erfassen"; override val fifoHint = "Wird automatisch mit den ältesten offenen Posten verrechnet."
    override fun atMostOpen(a: String) = "Höchstens $a offen"; override fun all(a: String) = "Alles: $a"; override val settle = "Verrechnen"
    override val noNfc = "Dieses Gerät hat kein NFC."
    override fun nfcHint(name: String) = "Beim Scannen wird sofort eine Schuld für $name gebucht – auch wenn Adebt geschlossen ist."
    override val amountPerScan = "Betrag pro Scan"; override val nfcOff = "NFC ist aus – einschalten"
    override val holdTag = "Halte jetzt den Tag an die Rückseite deines Handys."; override val tagWritten = "Tag beschrieben!"; override val close = "Schließen"
    override val password = "Passwort"; override val min6 = "Mindestens 6 Zeichen"; override val repeat = "Wiederholen"; override val next = "Weiter"
    override val timelineTitle = "Verlauf"; override val timelineSub = "Wann was entstanden ist – und was noch offen ist"
    override val nothingYet = "Noch nichts passiert"; override val nothingYetText = "Hier erscheinen alle Schulden und Zahlungen als Zeitstrahl."
    override val debtWord = "Schuld"; override fun stillOpenAmount(a: String) = "noch $a offen"; override val openWord = "offen"
    override fun hasPaid(name: String) = "$name hat gezahlt"; override val paymentReceived = "Zahlung erhalten"; override val fifoApplied = "mit ältesten Posten verrechnet"
    override fun itemDone(what: String) = "$what erledigt"; override val itemWord = "Posten"; override val manuallyChecked = "manuell abgehakt"
    override val quickAdd = "Schnell erfassen"; override val remind = "Erinnern"; override val shareVia = "Erinnerung teilen"
    override fun remindText(first: String, total: String, items: List<Pair<String, String>>) =
        if (items.size == 1) "Hey $first, kleine Erinnerung: Du hast bei mir noch $total offen" +
            (items[0].first.takeIf { it != noReason }?.let { " für $it" } ?: "") + ". Danke dir! 🙂"
        else "Hey $first, kleine Erinnerung: Du hast bei mir noch $total offen:\n" +
            items.joinToString("\n") { "• ${it.first}: ${it.second}" } + "\n\nDanke dir! 🙂"
    override val security = "Sicherheit"; override val appLock = "App-Sperre"
    override val appLockText = "Beim Öffnen mit Fingerabdruck oder Geräte-PIN entsperren. Beträge im Widget werden ausgeblendet."
    override val appLockUnavailable = "Richte zuerst eine Bildschirmsperre auf dem Handy ein."
    override val locked = "Adebt ist gesperrt"; override val lockedText = "Entsperre mit Fingerabdruck oder Geräte-PIN."
    override val unlock = "Entsperren"; override val unlockTitle = "Adebt entsperren"
    override val widget = "Widget"; override val widgetText = "Gesamtsumme und Plus-Knopf auf dem Startbildschirm: Startbildschirm gedrückt halten → Widgets → Adebt."
    override val settings = "Einstellungen"; override val appearance = "Design"
    override val themeAuto = "System"; override val themeLight = "Hell"; override val themeDark = "Dunkel"
    override val currency = "Währung"; override fun currencyAuto(code: String) = "Automatisch ($code)"
    override val currencyText = "Gilt für die ganze App. Beträge werden nicht umgerechnet, nur anders angezeigt."
    override val language = "Sprache"; override val languageAuto = "Automatisch"
    override val reminders = "Erinnerungen"; override fun remindersAt(time: String) = "Am Fälligkeitstag um $time, falls offen erneut nach 3 und 7 Tagen"
    override val screenshotBlock = "Screenshot-Sperre"
    override val screenshotBlockText = "Verhindert Screenshots und verbirgt die Vorschau unter „Letzte Apps“."
    override val screenshotBlockLocked = "Immer aktiv, solange die App-Sperre an ist."
    override val viaNfc = "Per NFC gebucht"
    override val hideAmounts = "Beträge verbergen"
    override val hideAmountsText = "Startseite und Widget zeigen Summen erst nach Antippen."
    override val tapToShow = "Tippen zum Anzeigen"
    override val autoBackup = "Automatisch sichern"
    override val autoBackupOff = "Jede Woche eine verschlüsselte Sicherung in einen Ordner deiner Wahl, z. B. auf der SD-Karte."
    override fun autoBackupOn(last: String?) = "Jede Woche" + (last?.let { " · zuletzt $it" } ?: "")
    override val autoBackupFailed = "Letzte Sicherung fehlgeschlagen. Tippe hier, um den Ordner neu zu wählen."
    override val autoBackupNotifTitle = "Automatische Sicherung fehlgeschlagen"
    override val autoBackupNotifText = "Der Ordner ist nicht erreichbar. Öffne Adebt → Mehr und wähle ihn neu."
    override fun overdueNotif(name: String, amount: String) = "$name: $amount überfällig"
    override val overdueNotifText = "Eine Schuld ist überfällig."; override val remindTomorrow = "Morgen erinnern"
    override val searchNames = "Name suchen"; override val noMatch = "Niemand gefunden"
    override val shareImage = "Als Bild teilen"; override val imageOpenItems = "Offene Posten"; override val imagePayments = "Zahlungen"
    override fun imageAsOf(d: String) = "Stand: $d"; override fun imageMore(n: Int) = "+ ${n.num()} weitere"
    override val repeatMonthly = "Jeden Monat wiederholen"; override fun repeatsOn(day: String) = "Jeden Monat am $day."
    override val stopRepeat = "Beenden"; override val repeatStopped = "Wiederholung beendet"; override val monthly = "Monatlich"
    override val profilePicture = "Profilbild"
}

object En : Strings {
    override val datePattern = "MMM d, yyyy"; override val shortDatePattern = "MMM d"
    override val today = "Today"; override val yesterday = "Yesterday"; override val tomorrow = "Tomorrow"
    override fun overdueSince(d: String) = "overdue since $d"; override fun dueOn(d: String) = "due $d"
    override fun added(amount: String, name: String) = "$amount added for $name"
    override fun nfcBooked(amount: String, name: String) = "NFC: $amount booked for $name"
    override fun paymentBooked(amount: String) = "Payment of $amount applied"
    override val undo = "Undo"; override val markedDone = "Marked as settled"; override val entryDeleted = "Entry deleted"
    override fun deleted(name: String) = "$name deleted"
    override val backupSaved = "Backup saved"; override fun backupFailed(m: String?) = "Backup failed" + (m?.let { ": $it" } ?: "")
    override val backupRestored = "Backup restored"; override val restoreFailed = "Restore failed"
    override val wrongPassword = "Wrong password"; override val badFile = "Not a valid Adebt backup"
    override fun nameTaken(name: String) = "\"$name\" already exists"
    override val tagReadOnly = "This tag is read-only."; override val tagTooSmall = "The tag doesn't have enough memory."
    override val tagUnsupported = "This tag type isn't supported."; override val tagWriteFailed = "Writing failed. Hold the tag still and try again."
    override val channelName = "Due dates"; override val channelDesc = "Reminder when a debt is due"
    override fun dueNotif(name: String, amount: String) = "$name: $amount due"; override val dueNotifText = "A debt is due today."
    override val dueNotifOpen = "Open Adebt to see it."
    override val navHome = "Overview"; override val navTimeline = "Timeline"; override val navMore = "More"; override val newDebt = "New debt"
    override val homeSubtitle = "Who still owes you"; override val noDebts = "No debts yet"
    override val noDebtsText = "Tap “New debt” to add your first entry in seconds."
    override fun openCount(n: Int) = "Open · ${n.num()}"; override val settledSection = "Settled"; override val openTotal = "Total open"
    override fun atPersons(n: Int) = when (n) { 0 -> "all settled"; 1 -> "from 1 person"; else -> "from ${n.num()} people" }
    override val allSettled = "All settled"; override fun openItems(n: Int) = if (n == 1) "1 open item" else "${n.num()} open items"
    override fun repaidOf(pct: Int, total: String) = "${pct.percent()} of $total paid back"
    override val more = "More"; override val archive = "Archive"; override val archiveSub = "All settled debts"; override val backup = "Backup"
    override val backupText = "Your data never leaves the device. When switching phones, create a password-protected backup file and copy it, e.g. to a USB stick."
    override val save = "Back up"; override val load = "Restore"; override val privacy = "Privacy"
    override val noInternet = "No internet"; override val noInternetText = "The app has no internet permission."
    override val encrypted = "Encrypted"; override val encryptedText = "Database encrypted with SQLCipher (AES-256), key in the Android Keystore."
    override val noGoogle = "No Google backup"; override val noGoogleText = "No Google services, no automatic cloud backup."
    override val nfcInfo = "Write tags under More → “Write NFC tag” or from a person's page."; override val openSource = "open source"
    override val encryptBackup = "Encrypt backup"; override val encryptBackupText = "The backup can't be opened without this password. Keep it safe."
    override val loadBackup = "Restore backup"; override val loadBackupText = "Warning: all current data will be replaced by the backup."
    override val backupFileName = "adebt-backup"
    override val back = "Back"; override val archiveEmpty = "Archive is empty"; override val archiveEmptyText = "Settled debts show up here automatically."
    override val writeTag = "Write NFC tag"; override val writeTagSub = "Scan the tag = debt booked instantly"; override val rename = "Rename"; override val deletePerson = "Delete person"; override val stillOpen = "still open"
    override fun credit(a: String) = "Credit: $a"; override val payment = "Payment"; override val debt = "Debt"
    override val tabOpen = "Open"; override val tabReview = "Review"; override val tabHistory = "History"
    override val noOpenItems = "No open items"; override fun owesNothing(name: String) = "$name doesn't owe you anything right now."
    override fun doneCount(n: Int) = "Settled · ${n.num()}"
    override val hide = "Hide"; override val show = "Show"; override val noEntries = "No entries yet."
    override fun deletePersonQ(name: String) = "Delete $name?"; override val deletePersonText = "All debts and payments of this person will be removed permanently."
    override val delete = "Delete"; override val deleteEntryQ = "Delete entry?"; override val deleteEntry = "Delete entry"; override fun willBeRemoved(what: String) = "$what will be removed."
    override val editEntry = "Edit"; override val editEntryTitle = "Edit entry"; override val entryUpdated = "Changes saved"
    override val noReason = "No reason"; override fun doneOn(d: String) = "settled $d"; override fun paidOf(paid: String, total: String) = "$paid of $total paid"
    override val r30 = "30 days"; override val r3m = "3 months"; override val r6m = "6 months"; override val r12m = "12 months"; override val rAll = "All time"
    override val cumulative = "Cumulative debts"; override val created = "Created"; override val repaid = "Settled"; override val open = "Open"
    override fun entriesInRange(n: Int) = "${n.num()} entries in this period"; override val avg = "avg."
    override val whoOwes = "Who owes you?"; override val amount = "Amount"; override val reasonOpt = "Reason (optional)"
    override fun entryDate(d: String) = "Date: $d"
    override fun dueAt(d: String) = "Due $d"; override val dueAndReminder = "Due date & reminder"; override val remove = "Remove"
    override fun saveAmount(a: String) = "Save $a"; override val apply = "Apply"; override val cancel = "Cancel"; override val saveBtn = "Save"
    override val recordPayment = "Record payment"; override val fifoHint = "Automatically applied to the oldest open items first."
    override fun atMostOpen(a: String) = "At most $a open"; override fun all(a: String) = "All: $a"; override val settle = "Apply"
    override val noNfc = "This device has no NFC."
    override fun nfcHint(name: String) = "Scanning instantly books a debt for $name – even when Adebt is closed."
    override val amountPerScan = "Amount per scan"; override val nfcOff = "NFC is off – turn on"
    override val holdTag = "Now hold the tag against the back of your phone."; override val tagWritten = "Tag written!"; override val close = "Close"
    override val password = "Password"; override val min6 = "At least 6 characters"; override val repeat = "Repeat"; override val next = "Next"
    override val timelineTitle = "Timeline"; override val timelineSub = "When things happened – and what is still open"
    override val nothingYet = "Nothing here yet"; override val nothingYetText = "All debts and payments appear here as a timeline."
    override val debtWord = "Debt"; override fun stillOpenAmount(a: String) = "$a still open"; override val openWord = "open"
    override fun hasPaid(name: String) = "$name paid"; override val paymentReceived = "Payment received"; override val fifoApplied = "applied to oldest items"
    override fun itemDone(what: String) = "$what settled"; override val itemWord = "Item"; override val manuallyChecked = "checked off manually"
    override val quickAdd = "Quick add"; override val remind = "Remind"; override val shareVia = "Share reminder"
    override fun remindText(first: String, total: String, items: List<Pair<String, String>>) =
        if (items.size == 1) "Hey $first, just a friendly reminder: you still owe me $total" +
            (items[0].first.takeIf { it != noReason }?.let { " for $it" } ?: "") + ". Thanks! 🙂"
        else "Hey $first, just a friendly reminder: you still owe me $total:\n" +
            items.joinToString("\n") { "• ${it.first}: ${it.second}" } + "\n\nThanks! 🙂"
    override val security = "Security"; override val appLock = "App lock"
    override val appLockText = "Unlock with fingerprint or device PIN when opening. Amounts in the widget are hidden."
    override val appLockUnavailable = "Set up a screen lock on your phone first."
    override val locked = "Adebt is locked"; override val lockedText = "Unlock with fingerprint or device PIN."
    override val unlock = "Unlock"; override val unlockTitle = "Unlock Adebt"
    override val widget = "Widget"; override val widgetText = "Total and a plus button on your home screen: long-press the home screen → Widgets → Adebt."
    override val settings = "Settings"; override val appearance = "Theme"
    override val themeAuto = "System"; override val themeLight = "Light"; override val themeDark = "Dark"
    override val currency = "Currency"; override fun currencyAuto(code: String) = "Automatic ($code)"
    override val currencyText = "Used across the whole app. Amounts are not converted, only shown differently."
    override val language = "Language"; override val languageAuto = "Automatic"
    override val reminders = "Reminders"; override fun remindersAt(time: String) = "On the due date at $time, and after 3 and 7 days if still open"
    override val screenshotBlock = "Block screenshots"
    override val screenshotBlockText = "Prevents screenshots and hides the preview in recent apps."
    override val screenshotBlockLocked = "Always on while the app lock is on."
    override val viaNfc = "Booked via NFC"
    override val hideAmounts = "Hide amounts"
    override val hideAmountsText = "Home screen and widget show totals only after a tap."
    override val tapToShow = "Tap to show"
    override val autoBackup = "Automatic backup"
    override val autoBackupOff = "An encrypted backup every week in a folder of your choice, e.g. on the SD card."
    override fun autoBackupOn(last: String?) = "Every week" + (last?.let { " · last $it" } ?: "")
    override val autoBackupFailed = "Last backup failed. Tap here to choose the folder again."
    override val autoBackupNotifTitle = "Automatic backup failed"
    override val autoBackupNotifText = "The folder can't be reached. Open Adebt → More and choose it again."
    override fun overdueNotif(name: String, amount: String) = "$name: $amount overdue"
    override val overdueNotifText = "A debt is overdue."; override val remindTomorrow = "Remind me tomorrow"
    override val searchNames = "Search names"; override val noMatch = "No one found"
    override val shareImage = "Share as image"; override val imageOpenItems = "Open items"; override val imagePayments = "Payments"
    override fun imageAsOf(d: String) = "As of $d"; override fun imageMore(n: Int) = "+ ${n.num()} more"
    override val repeatMonthly = "Repeat every month"; override fun repeatsOn(day: String) = "Every month on day $day"
    override val stopRepeat = "Stop"; override val repeatStopped = "Repetition stopped"; override val monthly = "Monthly"
    override val profilePicture = "Profile picture"
}
