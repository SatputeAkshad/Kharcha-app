package com.kharcha.app.data

import android.content.Context
import com.kharcha.app.widget.Widgets
import java.util.Calendar

data class Snapshot(val balance: Long, val today: Long, val month: Long, val budget: Long)

object Cats {
    val expense = listOf("Food", "Travel", "Bills", "Shop", "Health", "Fun", "Rent", "Other")
    val income = listOf("Salary", "Freelance", "Gift", "Other")
}

object Repo {
    private fun prefs(c: Context) = c.getSharedPreferences("kharcha", Context.MODE_PRIVATE)

    fun budget(c: Context): Long = prefs(c).getLong("budget", 2_500_000L) // ₹25,000

    suspend fun setBudget(c: Context, paise: Long) {
        prefs(c).edit().putLong("budget", paise).apply()
        Widgets.refresh(c)
    }

    suspend fun add(c: Context, paise: Long, category: String) {
        KharchaDb.get(c).dao().insert(Txn(paise = paise, category = category, ts = System.currentTimeMillis()))
        Widgets.refresh(c)
    }

    suspend fun remove(c: Context, t: Txn) {
        KharchaDb.get(c).dao().delete(t)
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
