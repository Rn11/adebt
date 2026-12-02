package de.adebt

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import de.adebt.data.AdebtDao
import de.adebt.data.Debt
import de.adebt.data.Payment
import de.adebt.data.Person
import de.adebt.ui.AdebtApp
import de.adebt.ui.AdebtTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

/**
 * Renders the main screens in every app language with sample data and saves PNGs to
 * app/build/screenshots, to check layout, truncation, right-to-left mirroring and formatting.
 * Compiled and run only with -Padebt.screenshots=true (GitHub workflow "Screenshots").
 */
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class ScreenshotTest(private val tag: String) {
    companion object {
        /** Language with a typical region, so currency and number formats match real phones. */
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun locales() = listOf(
            "en-US", "zh-CN", "hi-IN", "es-ES", "ar-EG", "fr-FR", "bn-BD",
            "pt-BR", "ru-RU", "in-ID", "ur-PK", "de-DE", "ja-JP",
        ).map { arrayOf<Any>(it) }
    }

    @get:Rule(order = 1) val rule = createAndroidComposeRule<ComponentActivity>()

    /** Puts exceptions that the coroutine test machinery only attaches as "suppressed" into the failure message. */
    @get:Rule(order = 0) val explain = org.junit.rules.TestRule { base, _ ->
        object : org.junit.runners.model.Statement() {
            override fun evaluate() {
                try { base.evaluate() } catch (e: Throwable) {
                    val causes = e.suppressed.joinToString("\n") { it.stackTraceToString() }
                    throw AssertionError("$e\n$causes", e)
                }
            }
        }
    }

    private val opts = RoborazziOptions(recordOptions = RoborazziOptions.RecordOptions(resizeScale = 0.5))

    @Test fun screens() {
        Locale.setDefault(Locale.forLanguageTag(tag))
        val app = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.setLanguage(app, null)
        Money.set(app, null)
        val vm = MainViewModel(app, FakeDao)
        val dir = "build/screenshots"
        val lang = tag.substringBefore('-')

        rule.setContent { AdebtTheme(dark = false) { AdebtApp(vm) } }
        rule.waitUntil(5_000) { vm.states.value != null }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$dir/$lang-1-home.png", opts)

        rule.onAllNodesWithText("Anna Schmidt").onLast().performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$dir/$lang-2-person.png", opts)
        rule.onAllNodesWithContentDescription(L.back).onFirst().performClick()
        rule.waitForIdle()

        rule.onAllNodesWithText(L.navTimeline).onFirst().performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$dir/$lang-3-timeline.png", opts)

        rule.onAllNodesWithText(L.navMore).onLast().performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$dir/$lang-4-more.png", opts)

        rule.onAllNodesWithText(L.navHome).onFirst().performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("$dir/$lang-5-home-again.png", opts)
        rule.onAllNodesWithText(L.newDebt, useUnmergedTree = true).onFirst().performClick()
        rule.waitForIdle()
        captureScreenRoboImage("$dir/$lang-6-add.png", opts)
    }
}

/** Fixed sample data: long and short names, large amounts, overdue and upcoming due dates, NFC, payments. */
private object FakeDao : AdebtDao {
    private const val DAY = 86_400_000L
    private val now = System.currentTimeMillis()
    private fun ago(days: Int) = now - days * DAY
    private fun dueIn(days: Int) = (now / DAY + days) * DAY

    private val persons = listOf(
        Person(1, "Anna Schmidt", ago(60)), Person(2, "Mohammed Al-Rashid", ago(50)),
        Person(3, "Lukas", ago(30)), Person(4, "Priya", ago(20), icon = 5), Person(5, "Sophie", ago(90)),
        Person(6, "Jonas", ago(15), icon = 13), // six persons: the home screen shows the search field
    )
    private val debts = listOf(
        Debt(1, 1, 4_500, "Pizza", ago(40)),
        Debt(2, 1, 123_456, "Flight to Lisbon", ago(10), dueAt = dueIn(5)),
        Debt(3, 1, 350, "Coffee", ago(0), source = Debt.SOURCE_NFC),
        Debt(4, 2, 30_000, "Rent share", ago(25), dueAt = dueIn(-3)),
        Debt(5, 3, 1_280, null, ago(3)),
        Debt(6, 4, 8_990, "Concert tickets", ago(7)),
        Debt(7, 5, 2_500, "Taxi", ago(80), manualSettledAt = ago(70)),
        Debt(8, 1, 1_299, "Netflix", ago(12), repeatDay = de.adebt.data.repeatDayOf(ago(12), java.time.ZoneId.systemDefault())),
        Debt(9, 6, 1_500, "Cinema", ago(2)),
    )
    private val payments = listOf(Payment(1, 1, 2_000, ago(5)))

    override fun persons(): Flow<List<Person>> = flowOf(persons)
    override fun debts(): Flow<List<Debt>> = flowOf(debts)
    override fun payments(): Flow<List<Payment>> = flowOf(payments)
    override suspend fun allPersons() = persons
    override suspend fun allDebts() = debts
    override suspend fun allPayments() = payments
    override suspend fun personByName(name: String) = persons.firstOrNull { it.name.equals(name, true) }
    override suspend fun debtCount(pid: Long) = debts.count { it.personId == pid }
    override suspend fun paymentCount(pid: Long) = payments.count { it.personId == pid }
    override suspend fun person(id: Long) = persons.firstOrNull { it.id == id }
    override suspend fun insertPerson(p: Person) = 0L
    override suspend fun insertDebt(d: Debt) = 0L
    override suspend fun insertPayment(p: Payment) = 0L
    override suspend fun insertPersons(p: List<Person>) {}
    override suspend fun insertDebts(d: List<Debt>) {}
    override suspend fun insertPayments(p: List<Payment>) {}
    override suspend fun updateDebt(d: Debt) {}
    override suspend fun updatePerson(p: Person) {}
    override suspend fun deleteDebt(id: Long) {}
    override suspend fun deletePayment(id: Long) {}
    override suspend fun deletePersonRow(id: Long) {}
    override suspend fun deleteDebtsOf(id: Long) {}
    override suspend fun deletePaymentsOf(id: Long) {}
    override suspend fun clearPersons() {}
    override suspend fun clearDebts() {}
    override suspend fun clearPayments() {}
}
