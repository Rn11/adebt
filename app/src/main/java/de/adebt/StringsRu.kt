package de.adebt

/** Russian plural: [one] for 1, 21 …, [few] for 2–4, 22–24 …, [many] otherwise. */
private fun ru(n: Int, one: String, few: String, many: String): String {
    val m10 = n % 10; val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> one
        m10 in 2..4 && m100 !in 12..14 -> few
        else -> many
    }
}

object Ru : Strings {
    override val datePattern = "d MMM yyyy"; override val shortDatePattern = "d MMM"
    override val today = "Сегодня"; override val yesterday = "Вчера"; override val tomorrow = "Завтра"
    override fun overdueSince(d: String) = "просрочено с $d"; override fun dueOn(d: String) = "срок $d"
    override fun added(amount: String, name: String) = "$amount добавлено: $name"
    override fun nfcBooked(amount: String, name: String) = "NFC: $amount записано на $name"
    override fun paymentBooked(amount: String) = "Платёж $amount учтён"
    override val undo = "Отменить"; override val markedDone = "Отмечено как погашенное"; override val entryDeleted = "Запись удалена"
    override fun deleted(name: String) = "$name: удалено"
    override val backupSaved = "Резервная копия сохранена"; override fun backupFailed(m: String?) = "Не удалось создать копию" + (m?.let { ": $it" } ?: "")
    override val backupRestored = "Резервная копия восстановлена"; override val restoreFailed = "Не удалось восстановить"
    override val wrongPassword = "Неверный пароль"; override val badFile = "Это не резервная копия Adebt"
    override fun nameTaken(name: String) = "«$name» уже существует"
    override val tagReadOnly = "Эта метка только для чтения."; override val tagTooSmall = "На метке недостаточно памяти."
    override val tagUnsupported = "Этот тип метки не поддерживается."; override val tagWriteFailed = "Ошибка записи. Держите метку неподвижно и попробуйте снова."
    override val channelName = "Сроки"; override val channelDesc = "Напоминание, когда наступает срок долга"
    override fun dueNotif(name: String, amount: String) = "$name: срок $amount"; override val dueNotifText = "Сегодня срок возврата долга."
    override val dueNotifOpen = "Откройте Adebt, чтобы посмотреть."
    override val navHome = "Обзор"; override val navTimeline = "История"; override val navMore = "Ещё"; override val newDebt = "Новый долг"
    override val homeSubtitle = "Кто вам ещё должен"; override val noDebts = "Долгов пока нет"
    override val noDebtsText = "Нажмите «Новый долг», чтобы добавить первую запись за пару секунд."
    override fun openCount(n: Int) = "Открытые · ${n.num()}"; override val settledSection = "Погашенные"; override val openTotal = "Всего к возврату"
    override fun atPersons(n: Int) = if (n == 0) "всё погашено" else "у ${n.num()} " + ru(n, "человека", "человек", "человек")
    override val allSettled = "Всё погашено"
    override fun openItems(n: Int) = "${n.num()} " + ru(n, "открытая позиция", "открытые позиции", "открытых позиций")
    override fun repaidOf(pct: Int, total: String) = "Возвращено ${pct.percent()} из $total"
    override val more = "Ещё"; override val archive = "Архив"; override val archiveSub = "Все погашенные долги"; override val backup = "Резервная копия"
    override val backupText = "Ваши данные никогда не покидают устройство. При смене телефона создайте защищённую паролем копию и перенесите её, например, на флешку."
    override val save = "Сохранить"; override val load = "Восстановить"; override val privacy = "Конфиденциальность"
    override val noInternet = "Без интернета"; override val noInternetText = "У приложения нет доступа к интернету."
    override val encrypted = "Шифрование"; override val encryptedText = "База данных зашифрована SQLCipher (AES-256), ключ в Android Keystore."
    override val noGoogle = "Без резервной копии Google"; override val noGoogleText = "Никаких сервисов Google и автоматического облачного копирования."
    override val nfcInfo = "Записать метку можно в разделе Ещё → «Записать NFC-метку» или на странице человека."; override val openSource = "открытый код"
    override val encryptBackup = "Зашифровать копию"; override val encryptBackupText = "Без этого пароля копию открыть нельзя. Запомните его."
    override val loadBackup = "Восстановить копию"; override val loadBackupText = "Внимание: все текущие данные будут заменены данными из копии."
    override val backupFileName = "adebt-backup"
    override val back = "Назад"; override val archiveEmpty = "Архив пуст"; override val archiveEmptyText = "Погашенные долги автоматически попадают сюда."
    override val writeTag = "Записать NFC-метку"; override val writeTagSub = "Сканируете метку — долг сразу записан"; override val rename = "Переименовать"; override val deletePerson = "Удалить человека"; override val stillOpen = "осталось"
    override fun credit(a: String) = "Переплата: $a"; override val payment = "Платёж"; override val debt = "Долг"
    override val tabOpen = "Открытые"; override val tabReview = "Обзор"; override val tabHistory = "История"
    override val noOpenItems = "Нет открытых позиций"; override fun owesNothing(name: String) = "$name сейчас вам ничего не должен."
    override fun doneCount(n: Int) = "Погашено · ${n.num()}"
    override val hide = "Скрыть"; override val show = "Показать"; override val noEntries = "Записей пока нет."
    override fun deletePersonQ(name: String) = "Удалить «$name»?"; override val deletePersonText = "Все долги и платежи этого человека будут удалены навсегда."
    override val delete = "Удалить"; override val deleteEntryQ = "Удалить запись?"; override val deleteEntry = "Удалить запись"; override fun willBeRemoved(what: String) = "«$what» будет удалено."
    override val editEntry = "Изменить"; override val editEntryTitle = "Изменить запись"; override val entryUpdated = "Изменения сохранены"
    override val noReason = "Без причины"; override fun doneOn(d: String) = "погашено $d"; override fun paidOf(paid: String, total: String) = "Оплачено $paid из $total"
    override val r30 = "30 дней"; override val r3m = "3 месяца"; override val r6m = "6 месяцев"; override val r12m = "12 месяцев"; override val rAll = "Всё время"
    override val cumulative = "Накопленные долги"; override val created = "Возникло"; override val repaid = "Погашено"; override val open = "Осталось"
    override fun entriesInRange(n: Int) = "${n.num()} " + ru(n, "запись", "записи", "записей") + " за период"; override val avg = "ср."
    override val whoOwes = "Кто вам должен?"; override val amount = "Сумма"; override val reasonOpt = "Причина (необязательно)"
    override fun dueAt(d: String) = "Срок: $d"; override val dueAndReminder = "Срок и напоминание"; override val remove = "Убрать"
    override fun saveAmount(a: String) = "Сохранить $a"; override val apply = "Применить"; override val cancel = "Отмена"; override val saveBtn = "Сохранить"
    override val recordPayment = "Записать платёж"; override val fifoHint = "Автоматически погашает самые старые открытые позиции."
    override fun atMostOpen(a: String) = "Не больше $a"; override fun all(a: String) = "Всё: $a"; override val settle = "Учесть"
    override val noNfc = "На этом устройстве нет NFC."
    override fun nfcHint(name: String) = "При сканировании сразу записывается долг для «$name», даже если Adebt закрыт."
    override val amountPerScan = "Сумма за одно сканирование"; override val nfcOff = "NFC выключен — включить"
    override val holdTag = "Приложите метку к задней стороне телефона."; override val tagWritten = "Метка записана!"; override val close = "Закрыть"
    override val password = "Пароль"; override val min6 = "Не менее 6 символов"; override val repeat = "Повторите"; override val next = "Далее"
    override val timelineTitle = "История"; override val timelineSub = "Что и когда произошло и что ещё не погашено"
    override val nothingYet = "Пока ничего"; override val nothingYetText = "Здесь все долги и платежи появляются на временной шкале."
    override val debtWord = "Долг"; override fun stillOpenAmount(a: String) = "осталось $a"; override val openWord = "открыт"
    override fun hasPaid(name: String) = "$name: оплата"; override val paymentReceived = "Платёж получен"; override val fifoApplied = "погашены самые старые позиции"
    override fun itemDone(what: String) = "$what: погашено"; override val itemWord = "Позиция"; override val manuallyChecked = "отмечено вручную"
    override val quickAdd = "Быстро добавить"; override val remind = "Напомнить"; override val shareVia = "Отправить напоминание"
    override fun remindText(first: String, total: String, items: List<Pair<String, String>>) =
        if (items.size == 1) "Привет, $first! Небольшое напоминание: ты мне ещё должен $total" +
            (items[0].first.takeIf { it != noReason }?.let { " за «$it»" } ?: "") + ". Спасибо! 🙂"
        else "Привет, $first! Небольшое напоминание: ты мне ещё должен $total:\n" +
            items.joinToString("\n") { "• ${it.first}: ${it.second}" } + "\n\nСпасибо! 🙂"
    override val security = "Безопасность"; override val appLock = "Блокировка приложения"
    override val appLockText = "Разблокировка отпечатком или PIN-кодом устройства при открытии. Суммы в виджете скрываются."
    override val appLockUnavailable = "Сначала настройте блокировку экрана на телефоне."
    override val locked = "Adebt заблокирован"; override val lockedText = "Разблокируйте отпечатком или PIN-кодом устройства."
    override val unlock = "Разблокировать"; override val unlockTitle = "Разблокировать Adebt"
    override val widget = "Виджет"; override val widgetText = "Общая сумма и кнопка «+» на главном экране: долгое нажатие на главный экран → Виджеты → Adebt."
    override val settings = "Настройки"; override val appearance = "Тема"
    override val themeAuto = "Авто"; override val themeLight = "Светлая"; override val themeDark = "Тёмная"
    override val currency = "Валюта"; override fun currencyAuto(code: String) = "Автоматически ($code)"
    override val currencyText = "Действует во всём приложении. Суммы не пересчитываются, меняется только отображение."
    override val language = "Язык"; override val languageAuto = "Автоматически"
    override val reminders = "Напоминания"; override fun remindersAt(time: String) = "В день срока в $time"
    override val screenshotBlock = "Запрет скриншотов"
    override val screenshotBlockText = "Запрещает скриншоты и скрывает превью в списке недавних приложений."
    override val screenshotBlockLocked = "Всегда включено, пока включена блокировка приложения."
    override val viaNfc = "Записано через NFC"
    override val hideAmounts = "Скрывать суммы"
    override val hideAmountsText = "Главный экран и виджет показывают суммы только после нажатия."
    override val tapToShow = "Нажмите, чтобы показать"
}
