package com.kharcha.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kharcha.app.Launch
import com.kharcha.app.MainVm
import com.kharcha.app.data.Cats
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Txn
import com.kharcha.app.groupedInput
import com.kharcha.app.parsePaise
import com.kharcha.app.rupees
import com.kharcha.app.rupeesAbs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

@Composable
fun KharchaApp(vm: MainVm, launch: Launch?, consume: () -> Unit) {
    val list by vm.txns.collectAsState()
    val budget by vm.budget.collectAsState()
    var screen by rememberSaveable { mutableStateOf("home") }
    var addExp by rememberSaveable { mutableStateOf(true) }
    var addCat by rememberSaveable { mutableStateOf<String?>(null) }
    var showBudget by remember { mutableStateOf(false) }

    LaunchedEffect(launch) {
        if (launch != null) {
            addExp = launch.type != "inc"
            addCat = launch.cat
            screen = "add"
            consume()
        }
    }
    BackHandler(screen != "home") { screen = "home" }

    Column(Modifier.fillMaxSize().background(Ink).systemBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when (screen) {
                "add" -> key(addExp, addCat) {
                    AddScreen(addExp, addCat, onBack = { screen = "home" }) { paise, cat ->
                        vm.add(paise, cat)
                        screen = "home"
                    }
                }
                "history" -> HistoryScreen(list) { vm.remove(it) }
                else -> HomeScreen(
                    list, budget,
                    onAdd = { addExp = true; addCat = null; screen = "add" },
                    onHistory = { screen = "history" },
                    onBudget = { showBudget = true },
                )
            }
        }
        if (screen != "add") NavBar(screen) { screen = it }
    }

    if (showBudget) BudgetDialog(budget, { showBudget = false }) { vm.setBudget(it); showBudget = false }
}

@Composable
private fun NavBar(current: String, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).border(3.dp, Cream)) {
        listOf("home" to "HOME", "history" to "HISTORY").forEach { (id, label) ->
            val on = current == id
            Box(
                Modifier.weight(1f).fillMaxHeight().clickable { go(id) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(5.dp).background(if (on) Accent else Ink))
                Mono(label, 14.sp, color = if (on) Cream else Muted, bold = true)
            }
        }
    }
}

private fun dayLabel(ts: Long): String {
    val d = Repo.startOfDay()
    return when {
        ts >= d -> "Today"
        ts >= d - 86_400_000L -> "Yesterday"
        else -> SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(ts))
    }
}

@Composable
private fun TxnRow(t: Txn, onDelete: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Mono(t.category, 15.sp, bold = true)
            Mono(dayLabel(t.ts), 12.sp, color = Muted)
        }
        Mono(
            (if (t.paise < 0) "−" else "+") + rupeesAbs(t.paise), 15.sp, bold = true,
            color = if (t.paise < 0) Expense else Income,
        )
        if (onDelete != null) {
            Box(Modifier.padding(start = 6.dp).size(44.dp).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                Mono("✕", 16.sp, color = Muted, bold = true)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
}

@Composable
private fun HomeScreen(list: List<Txn>, budget: Long, onAdd: () -> Unit, onHistory: () -> Unit, onBudget: () -> Unit) {
    val balance = list.sumOf { it.paise }
    val d = Repo.startOfDay()
    val m = Repo.startOfMonth()
    val today = list.filter { it.paise < 0 && it.ts >= d }.sumOf { -it.paise }
    val month = list.filter { it.paise < 0 && it.ts >= m }.sumOf { -it.paise }
    val frac = if (budget > 0) min(1f, month.toFloat() / budget) else 0f

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(34.dp).nb(Accent, Cream, 3.dp), contentAlignment = Alignment.Center) {
                        Heading("₹", 16.sp, color = Ink)
                    }
                    Heading("Kharcha", 22.sp)
                }
                Mono(SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date()).uppercase(), 13.sp, color = Muted, bold = true)
            }
        }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("BALANCE", 12.sp, color = Muted, bold = true)
                        Mono("ALL ACCOUNTS", 12.sp, color = Muted, bold = true)
                    }
                    Heading(rupees(balance), if (rupees(balance).length > 9) 30.sp else 40.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("TODAY", 13.sp, color = Muted)
                        Mono("−" + rupeesAbs(today), 13.sp, color = Expense, bold = true)
                    }
                    Column(Modifier.clickable { onBudget() }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Mono("MONTH BUDGET ✎", 12.sp, color = Muted)
                            Mono(rupeesAbs(month) + " / " + rupeesAbs(budget), 12.sp, color = Muted)
                        }
                        Box(Modifier.fillMaxWidth().height(16.dp).border(2.dp, Cream)) {
                            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(if (frac > 0.85f) Expense else Accent))
                        }
                    }
                }
            }
        }
        item { NbButton("+ ADD EXPENSE", onAdd, Modifier.fillMaxWidth()) }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Heading("Recent", 14.sp)
                Box(Modifier.clickable { onHistory() }.padding(vertical = 10.dp)) { Mono("SEE ALL →", 13.sp, color = Accent, bold = true) }
            }
        }
        if (list.isEmpty()) item { Mono("Nothing yet. Tap + ADD EXPENSE to log your first one.", 13.sp, color = Muted) }
        items(list.take(6), key = { it.id }) { TxnRow(it) }
    }
}

@Composable
private fun HistoryScreen(list: List<Txn>, onDelete: (Txn) -> Unit) {
    var pending by remember { mutableStateOf<Txn?>(null) }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 20.dp)) {
        Heading("History", 26.sp)
        LazyColumn(Modifier.weight(1f).padding(top = 12.dp)) {
            if (list.isEmpty()) item { Mono("No entries yet.", 13.sp, color = Muted) }
            items(list, key = { it.id }) { t -> TxnRow(t) { pending = t } }
        }
    }
    pending?.let { t ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Delete this entry?") },
            text = { Text(t.category + "  " + rupees(t.paise)) },
            confirmButton = { TextButton({ onDelete(t); pending = null }) { Text("DELETE") } },
            dismissButton = { TextButton({ pending = null }) { Text("CANCEL") } },
        )
    }
}

@Composable
private fun AddScreen(startExp: Boolean, startCat: String?, onBack: () -> Unit, onSave: (Long, String) -> Unit) {
    var isExp by remember { mutableStateOf(startExp) }
    var cat by remember { mutableStateOf(startCat ?: if (startExp) "Food" else "Salary") }
    var amt by remember { mutableStateOf("") }
    val cats = if (isExp) Cats.expense else Cats.income
    val paise = runCatching { parsePaise(amt) }.getOrDefault(0L)

    fun press(k: String) {
        var a = amt
        when (k) {
            "DEL" -> a = a.dropLast(1)
            "." -> if ('.' !in a) a = (a.ifEmpty { "0" }) + "."
            else -> a = if (a == "0") k else a + k
        }
        val dot = a.indexOf('.')
        if (dot >= 0 && a.length - dot > 3) return
        if (a.replace(".", "").length > 8) return
        amt = a
    }

    val shown = groupedInput(amt)
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.height(44.dp).clickable { onBack() }.padding(end = 12.dp), contentAlignment = Alignment.CenterStart) {
                Mono("← BACK", 15.sp, bold = true)
            }
            Row(Modifier.border(3.dp, Cream)) {
                listOf(true to "EXPENSE", false to "INCOME").forEach { (exp, label) ->
                    val on = isExp == exp
                    Box(
                        Modifier.height(40.dp).background(if (on) Cream else Ink).clickable {
                            isExp = exp; cat = if (exp) "Food" else "Salary"
                        }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) { Mono(label, 13.sp, color = if (on) Ink else Cream, bold = true) }
                }
            }
        }

        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Bottom) {
            Mono("AMOUNT", 12.sp, color = Muted, bold = true)
            Heading(
                "₹$shown",
                when { shown.length <= 6 -> 52.sp; shown.length <= 8 -> 42.sp; else -> 32.sp },
                color = if (amt.isEmpty()) Muted else Cream,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Mono("CATEGORY", 12.sp, color = Muted, bold = true)
            cats.chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c ->
                        val on = c == cat
                        Box(
                            Modifier.weight(1f).height(44.dp).nb(if (on) Cream else CardBg, null, border = 2.dp).clickable { cat = c },
                            contentAlignment = Alignment.Center,
                        ) { Mono(c.uppercase(), 11.sp, color = if (on) Ink else Cream, bold = true) }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "DEL")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        Box(
                            Modifier.weight(1f).height(54.dp).nb(CardBg, null, border = 2.dp).clickable { press(k) },
                            contentAlignment = Alignment.Center,
                        ) { Mono(k, if (k == "DEL") 16.sp else 20.sp, bold = true) }
                    }
                }
            }
        }

        NbButton(
            if (paise > 0) "SAVE " + (if (isExp) "−" else "+") + rupees(paise) else if (isExp) "SAVE EXPENSE" else "SAVE INCOME",
            { onSave(if (isExp) -paise else paise, cat) },
            Modifier.fillMaxWidth(),
            enabled = paise > 0,
        )
    }
}

@Composable
private fun BudgetDialog(current: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf((current / 100).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget (₹)") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { v -> if (v.length <= 8 && v.all { it.isDigit() }) text = v },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        },
        confirmButton = { TextButton({ onSave(parsePaise(text.ifEmpty { "0" })) }) { Text("SAVE") } },
        dismissButton = { TextButton(onDismiss) { Text("CANCEL") } },
    )
}
