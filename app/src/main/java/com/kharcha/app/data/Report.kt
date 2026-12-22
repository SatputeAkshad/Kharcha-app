package com.kharcha.app.data

import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class Period(val label: String, val unit: Int) {
    WEEK("Week", Calendar.WEEK_OF_YEAR),
    MONTH("Month", Calendar.MONTH),
    YEAR("Year", Calendar.YEAR),
}

data class Summary(val label: String, val from: Long, val to: Long, val income: Long, val spent: Long) {
    val net: Long get() = income - spent
}

object Report {
    private fun cal(): Calendar = Calendar.getInstance().apply {
        firstDayOfWeek = Calendar.MONDAY
        minimalDaysInFirstWeek = 4
    }

    /** Start of the period [offset] periods ago (0 = the current one). Weeks start on Monday. */
    fun start(p: Period, offset: Int): Long {
        val c = cal()
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0)
        c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        when (p) {
            Period.WEEK -> c.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            Period.MONTH -> c.set(Calendar.DAY_OF_MONTH, 1)
            Period.YEAR -> c.set(Calendar.DAY_OF_YEAR, 1)
        }
        c.add(p.unit, -offset)
        return c.timeInMillis
    }

    private fun label(p: Period, from: Long, to: Long): String {
        val en = Locale.ENGLISH
        return when (p) {
            Period.WEEK -> {
                val f = SimpleDateFormat("d MMM", en)
                f.format(Date(from)) + " – " + f.format(Date(to - 1))
            }
            Period.MONTH -> SimpleDateFormat("MMM yyyy", en).format(Date(from))
            Period.YEAR -> SimpleDateFormat("yyyy", en).format(Date(from))
        }
    }

    fun summarize(list: List<Txn>, p: Period, offset: Int): Summary {
        val from = start(p, offset)
        val to = start(p, offset - 1)
        var income = 0L
        var spent = 0L
        for (t in list) {
            if (t.ts < from || t.ts >= to) continue
            if (t.paise > 0 && t.category !in Cats.nonIncome) income += t.paise
            if (t.paise < 0 && t.category !in Cats.nonSpend) spent += -t.paise
        }
        return Summary(label(p, from, to), from, to, income, spent)
    }

    /** Spending per category in the given period, biggest first. */
    fun byCategory(list: List<Txn>, p: Period, offset: Int): List<Pair<String, Long>> {
        val from = start(p, offset)
        val to = start(p, offset - 1)
        return list.filter { it.ts in from until to && it.paise < 0 && it.category !in Cats.nonSpend }
            .groupBy { it.category }
            .map { (k, v) -> k to v.sumOf { -it.paise } }
            .sortedByDescending { it.second }
    }
}

/** Builds the sheets of the Excel file. */
object Exporter {
    private fun rs(paise: Long): BigDecimal = BigDecimal.valueOf(paise, 2)

    private fun typeOf(t: Txn): String = when {
        t.category == "Lent" -> "Lent"
        t.category == "Repaid" -> "Repaid"
        t.category == "Adjust" -> "Adjustment"
        t.paise < 0 -> "Expense"
        else -> "Income"
    }

    fun sheets(txns: List<Txn>, loans: List<Loan>): List<Xlsx.Sheet> {
        val en = Locale.ENGLISH
        val day = SimpleDateFormat("yyyy-MM-dd", en)
        val time = SimpleDateFormat("HH:mm", en)
        val ym = SimpleDateFormat("yyyy-MM", en)
        val asc = txns.sortedBy { it.ts }
        val wk = Calendar.getInstance().apply { firstDayOfWeek = Calendar.MONDAY; minimalDaysInFirstWeek = 4 }

        val all = Xlsx.Sheet(
            "Transactions",
            listOf("Date", "Time", "Type", "Category", "Note", "Amount (Rs)", "Year", "Month", "Week", "Paid with"),
            asc.map { t ->
                wk.timeInMillis = t.ts
                listOf(
                    day.format(Date(t.ts)), time.format(Date(t.ts)), typeOf(t), t.category, t.note, rs(t.paise),
                    wk.get(Calendar.YEAR), wk.get(Calendar.MONTH) + 1, wk.get(Calendar.WEEK_OF_YEAR),
                    if (t.cash) "Cash" else "Bank / UPI",
                )
            },
        )

        fun periodSheet(name: String, first: String, p: Period): Xlsx.Sheet {
            val earliest = asc.firstOrNull()?.ts ?: System.currentTimeMillis()
            val rows = mutableListOf<List<Any?>>()
            var off = 0
            while (off < 600) {
                val s = Report.summarize(txns, p, off)
                val fmt = when (p) {
                    Period.WEEK -> day.format(Date(s.from))
                    Period.MONTH -> ym.format(Date(s.from))
                    Period.YEAR -> SimpleDateFormat("yyyy", en).format(Date(s.from))
                }
                rows.add(listOf(fmt, rs(s.income), rs(s.spent), rs(s.net)))
                if (s.from <= earliest) break
                off++
            }
            return Xlsx.Sheet(name, listOf(first, "Income (Rs)", "Spent (Rs)", "Net (Rs)"), rows.reversed())
        }

        val cats = asc.filter { it.paise < 0 && it.category !in Cats.nonSpend }
            .groupBy { ym.format(Date(it.ts)) to it.category }
            .map { (k, v) -> listOf<Any?>(k.first, k.second, rs(v.sumOf { -it.paise })) }
            .sortedWith(compareBy({ it[0] as String }, { -(it[2] as BigDecimal).toDouble() }))

        val owed = loans.sortedBy { it.createdTs }.map { l ->
            listOf<Any?>(
                l.name, rs(l.paise), day.format(Date(l.createdTs)),
                l.dueTs?.let { day.format(Date(it)) } ?: "",
                if (l.settledTs == null) "Owed" else "Received",
                l.settledTs?.let { day.format(Date(it)) } ?: "",
            )
        }

        return listOf(
            all,
            periodSheet("Weekly", "Week starting (Mon)", Period.WEEK),
            periodSheet("Monthly", "Month", Period.MONTH),
            periodSheet("Yearly", "Year", Period.YEAR),
            Xlsx.Sheet("By category", listOf("Month", "Category", "Spent (Rs)"), cats),
            Xlsx.Sheet("Owed", listOf("Person", "Amount (Rs)", "Lent on", "Reminder", "Status", "Received on"), owed),
        )
    }
}
