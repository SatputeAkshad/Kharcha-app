package com.kharcha.app.data

import android.content.Context
import com.kharcha.app.reminder.Reminders
import com.kharcha.app.widget.Widgets
import java.util.Calendar

data class Snapshot(val balance: Long, val today: Long, val month: Long, val budget: Long)

object Cats {
    val expense = listOf("Food", "Travel", "Bills", "Shop", "Health", "Fun", "Rent", "Other")
    val income = listOf("Salary", "Freelance", "Gift", "Other")

    /** Categories that move your balance but are not your own spending. */
    val nonSpend = setOf("Adjust", "Lent")

    /** Positive entries that are not new income (a correction, or a friend paying you back). */
    val nonIncome = setOf("Adjust", "Repaid")
}

object Repo {
    private fun prefs(c: Context) = c.getSharedPreferences("kharcha", Context.MODE_PRIVATE)

    fun budget(c: Context): Long = prefs(c).getLong("budget", 2_500_000L) // ₹25,000

    suspend fun setBudget(c: Context, paise: Long) {
        prefs(c).edit().putLong("budget", paise).apply()
        Widgets.refresh(c)
    }

    suspend fun add(c: Context, paise: Long, category: String, note: String = "") {
        KharchaDb.get(c).dao().insert(Txn(paise = paise, category = category, note = note, ts = System.currentTimeMillis()))
        Widgets.refresh(c)
    }

    /** Your own categories. [type] is "exp" or "inc". */
    fun customCats(c: Context, type: String): List<String> =
        (prefs(c).getString("cats_$type", "") ?: "").split("\n").filter { it.isNotBlank() }

    fun saveCustomCats(c: Context, type: String, list: List<String>) {
        prefs(c).edit().putString("cats_$type", list.joinToString("\n")).apply()
    }

    suspend fun remove(c: Context, t: Txn) {
        KharchaDb.get(c).dao().delete(t)
        Widgets.refresh(c)
    }

    /** Make the balance equal [target] by recording the difference as an "Adjust" entry. */
    suspend fun setBalance(c: Context, target: Long) {
        val dao = KharchaDb.get(c).dao()
        val diff = target - dao.balance()
        if (diff != 0L) {
            dao.insert(Txn(paise = diff, category = "Adjust", note = "Balance set", ts = System.currentTimeMillis()))
        }
        Widgets.refresh(c)
    }

    /** You paid [paise] for [name]. Your balance drops now; it comes back when you mark it received. */
    suspend fun lend(c: Context, name: String, paise: Long, remindAfterDays: Int?) {
        val db = KharchaDb.get(c)
        val now = System.currentTimeMillis()
        val due = remindAfterDays?.let { Reminders.dueAt(it) }
        val id = db.loans().insert(Loan(name = name, paise = paise, createdTs = now, dueTs = due))
        db.dao().insert(Txn(paise = -paise, category = "Lent", note = name, ts = now))
        if (due != null) Reminders.schedule(c, id, due)
        Widgets.refresh(c)
    }

    /** [loan] was paid back: the money returns to your balance and the reminder stops. */
    suspend fun received(c: Context, loan: Loan) {
        val db = KharchaDb.get(c)
        val now = System.currentTimeMillis()
        db.loans().settle(loan.id, now)
        db.dao().insert(Txn(paise = loan.paise, category = "Repaid", note = loan.name, ts = now))
        Reminders.cancel(c, loan.id)
        Widgets.refresh(c)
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
        return Snapshot(d.balance(), d.spentSince(startOfDay()), d.spentSince(startOfMonth()), budget(c))
    }
}
