package com.kharcha.app.data

import android.content.Context
import com.kharcha.app.reminder.Reminders
import com.kharcha.app.sync.Sync
import com.kharcha.app.widget.Widgets
import java.util.Calendar

/** A friend you paid for: [phone] may be empty. */
data class Person(val name: String, val phone: String)

data class Snapshot(val balance: Long, val today: Long, val month: Long, val budget: Long, val cash: Long = 0L)

object Cats {
    val expense = listOf("Food", "Travel", "Bills", "Shop", "Health", "Fun", "Rent", "Other")
    val income = listOf("Salary", "Freelance", "Gift", "Other")

    /** Categories that move your balance but are not your own spending. */
    val nonSpend = setOf("Adjust", "Lent", "Transfer")

    /** Positive entries that are not new income (a correction, or a friend paying you back). */
    val nonIncome = setOf("Adjust", "Repaid", "Transfer")
}

object Repo {
    const val DEFAULT_BUDGET = 2_500_000L // Rs 25,000

    private fun prefs(c: Context) = c.getSharedPreferences("kharcha", Context.MODE_PRIVATE)

    // ---- Settings (budget and your own categories). They sync as one small record. ----

    fun budget(c: Context): Long = prefs(c).getLong("budget", DEFAULT_BUDGET)

    /** Your own categories. [type] is "exp" or "inc". */
    fun customCats(c: Context, type: String): List<String> =
        (prefs(c).getString("cats_$type", "") ?: "").split("\n").filter { it.isNotBlank() }

    fun settingsUpdatedAt(c: Context): Long = prefs(c).getLong("settings_updated", 0L)
    fun settingsDirty(c: Context): Boolean = prefs(c).getBoolean("settings_dirty", false)
    fun markSettingsClean(c: Context) { prefs(c).edit().putBoolean("settings_dirty", false).apply() }

    /** True if the budget or categories were ever changed from the defaults. */
    fun hasCustomSettings(c: Context): Boolean =
        budget(c) != DEFAULT_BUDGET || customCats(c, "exp").isNotEmpty() || customCats(c, "inc").isNotEmpty()

    fun touchSettings(c: Context) {
        prefs(c).edit().putLong("settings_updated", System.currentTimeMillis()).putBoolean("settings_dirty", true).apply()
    }

    fun applyRemoteSettings(c: Context, budget: Long, exp: List<String>, inc: List<String>, updatedAt: Long) {
        prefs(c).edit()
            .putLong("budget", budget)
            .putString("cats_exp", exp.joinToString("\n"))
            .putString("cats_inc", inc.joinToString("\n"))
            .putLong("settings_updated", updatedAt)
            .putBoolean("settings_dirty", false)
            .apply()
    }

    suspend fun setBudget(c: Context, paise: Long) {
        prefs(c).edit().putLong("budget", paise).apply()
        touchSettings(c)
        Widgets.refresh(c)
        Sync.request(c)
    }

    fun saveCustomCats(c: Context, type: String, list: List<String>) {
        prefs(c).edit().putString("cats_$type", list.joinToString("\n")).apply()
        touchSettings(c)
        Sync.request(c)
    }

    /** The name that goes in reminder messages ("...return Rs 300 to <name>"). */
    fun myName(c: Context): String = prefs(c).getString("my_name", "") ?: ""
    fun setMyName(c: Context, name: String) { prefs(c).edit().putString("my_name", name.trim()).apply() }

    // ---- Entries ----

    suspend fun add(c: Context, paise: Long, category: String, note: String = "", cash: Boolean = false) {
        KharchaDb.get(c).dao().insert(Txn(paise = paise, category = category, note = note, ts = System.currentTimeMillis(), cash = cash))
        Widgets.refresh(c)
        Sync.request(c)
    }

    suspend fun remove(c: Context, t: Txn) {
        KharchaDb.get(c).dao().softDelete(t.id, System.currentTimeMillis())
        Widgets.refresh(c)
        Sync.request(c)
    }

    /** Make the balance equal [target] by recording the difference as an "Adjust" entry. */
    suspend fun setBalance(c: Context, target: Long) {
        val dao = KharchaDb.get(c).dao()
        val diff = target - dao.balance()
        if (diff != 0L) {
            dao.insert(Txn(paise = diff, category = "Adjust", note = "Balance set", ts = System.currentTimeMillis()))
        }
        Widgets.refresh(c)
        Sync.request(c)
    }

    /** Make the cash in hand equal [target], recording the difference as an "Adjust" entry. */
    suspend fun setCash(c: Context, target: Long) {
        val dao = KharchaDb.get(c).dao()
        val diff = target - dao.cashBalance()
        if (diff != 0L) {
            dao.insert(Txn(paise = diff, category = "Adjust", note = "Cash set", ts = System.currentTimeMillis(), cash = true))
        }
        Widgets.refresh(c)
        Sync.request(c)
    }

    /** Took [paise] out of the bank / UPI balance as cash. Not spending: it only moves money between the two. */
    suspend fun withdraw(c: Context, paise: Long) {
        val dao = KharchaDb.get(c).dao()
        val now = System.currentTimeMillis()
        dao.insert(Txn(paise = -paise, category = "Transfer", note = "To cash", ts = now))
        dao.insert(Txn(paise = paise, category = "Transfer", note = "From bank", ts = now, cash = true))
        Widgets.refresh(c)
        Sync.request(c)
    }

    /** You paid [paise] for [name]. Your balance drops now; it comes back when you mark it received. */
    suspend fun lend(c: Context, name: String, paise: Long, remindAfterDays: Int?, phone: String = "") {
        lendOne(c, name, phone, paise, System.currentTimeMillis(), remindAfterDays)
        Widgets.refresh(c)
        Sync.request(c)
    }

    private suspend fun lendOne(c: Context, name: String, phone: String, paise: Long, now: Long, remindAfterDays: Int?) {
        val db = KharchaDb.get(c)
        val due = remindAfterDays?.let { Reminders.dueAt(it) }
        val id = db.loans().insert(Loan(name = name, paise = paise, createdTs = now, dueTs = due, phone = phone))
        db.dao().insert(Txn(paise = -paise, category = "Lent", note = name, ts = now))
        if (due != null) Reminders.schedule(c, id, due)
    }

    /** What each person owes when [total] is split equally between [people] (and you, if [includeMe]). */
    fun shares(total: Long, people: Int, includeMe: Boolean): Pair<Long, Long> {
        val n = people + if (includeMe) 1 else 0
        if (n <= 0) return 0L to 0L
        val each = total / n
        return each to (total - each * people) // second = what is left for you (or for the first person)
    }

    /**
     * You paid [total] for a group. Each friend's equal share is saved as money owed to you (with a reminder),
     * and your own share, if you are in the split, is saved as a normal expense in [category].
     */
    suspend fun split(
        c: Context, total: Long, category: String, note: String,
        people: List<Person>, includeMe: Boolean, remindAfterDays: Int?,
    ) {
        if (people.isEmpty()) return
        val now = System.currentTimeMillis()
        val (each, rest) = shares(total, people.size, includeMe)
        if (each <= 0L) return
        people.forEachIndexed { i, p ->
            // Without you in the split, the odd paise go to the first friend.
            val share = if (!includeMe && i == 0) each + rest else each
            lendOne(c, p.name, p.phone, share, now, remindAfterDays)
        }
        if (includeMe && rest > 0L) {
            KharchaDb.get(c).dao().insert(Txn(paise = -rest, category = category, note = note, ts = now))
        }
        Widgets.refresh(c)
        Sync.request(c)
    }

    /** [loan] was paid back: the money returns to your balance and the reminder stops. */
    suspend fun received(c: Context, loan: Loan) {
        val db = KharchaDb.get(c)
        val now = System.currentTimeMillis()
        db.loans().settle(loan.id, now)
        db.dao().insert(Txn(paise = loan.paise, category = "Repaid", note = loan.name, ts = now))
        Reminders.cancel(c, loan.id)
        Widgets.refresh(c)
        Sync.request(c)
    }

    fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun startOfMonth(): Long = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    suspend fun snapshot(c: Context): Snapshot {
        val d = KharchaDb.get(c).dao()
        return Snapshot(d.balance(), d.spentSince(startOfDay()), d.spentSince(startOfMonth()), budget(c), d.cashBalance())
    }
}
