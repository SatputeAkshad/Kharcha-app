package com.kharcha.app

import com.kharcha.app.data.Exporter
import com.kharcha.app.data.Loan
import com.kharcha.app.data.Txn
import com.kharcha.app.data.Xlsx
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class XlsxTest {
    @Test
    fun writesWorkbook() {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val txns = listOf(
            Txn(1, 5_200_000, "Salary", "", now - 40 * day),
            Txn(2, -42_000, "Food", "Lunch & chai <office>", now - 2 * day),
            Txn(3, -150_000, "Lent", "Rahul", now - day),
            Txn(4, -30_000, "Travel", "", now),
        )
        val loans = listOf(Loan(1, "Rahul", 150_000, "", now - day, now + 2 * day, null))
        val out = File("build/test-output/sample.xlsx")
        out.parentFile.mkdirs()
        out.outputStream().use { Xlsx.write(it, Exporter.sheets(txns, loans)) }
        assertTrue(out.length() > 500)
    }
}
