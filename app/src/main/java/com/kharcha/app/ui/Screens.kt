package com.kharcha.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kharcha.app.Launch
import com.kharcha.app.MainVm
import com.kharcha.app.data.Cats
import com.kharcha.app.data.Loan
import com.kharcha.app.data.Period
import com.kharcha.app.data.Report
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Txn
import com.kharcha.app.data.Xlsx
import com.kharcha.app.groupedInput
import com.kharcha.app.parsePaise
import com.kharcha.app.rupees
import com.kharcha.app.rupeesAbs
import java.math.BigDecimal
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

@Composable
fun KharchaApp(vm: MainVm, launch: Launch?, consume: () -> Unit) {
    val ctx = LocalContext.current
    val list by vm.txns.collectAsState()
    val loans by vm.loans.collectAsState()
    val budget by vm.budget.collectAsState()
    val customExp by vm.customExp.collectAsState()
    val customInc by vm.customInc.collectAsState()
    var screen by rememberSaveable { mutableStateOf("home") }
    var addMode by rememberSaveable { mutableStateOf("exp") }
    var addCat by rememberSaveable { mutableStateOf<String?>(null) }
    var showBudget by remember { mutableStateOf(false) }
    var showBalance by remember { mutableStateOf(false) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(Xlsx.MIME)) { uri ->
        if (uri != null) vm.export(uri)
    }

    LaunchedEffect(launch) {
        if (launch != null) {
            if (launch.type == "owed") {
                screen = "owed"
            } else {
                addMode = if (launch.type == "inc") "inc" else "exp"
                addCat = launch.cat
                screen = "add"
            }
            consume()
        }
    }
    BackHandler(screen != "home") { screen = "home" }

    Column(Modifier.fillMaxSize().background(Ink).systemBarsPadding()) {
        Box(Modifier.weight(1f)) {
            when (screen) {
                "add" -> key(addMode, addCat) {
                    AddScreen(
                        startMode = addMode,
                        startCat = addCat,
                        names = loans.map { it.name }.distinct().take(6),
                        customExp = customExp,
                        customInc = customInc,
                        onBack = { screen = "home" },
                        onSave = { paise, cat, note -> vm.add(paise, cat, note); screen = "home" },
                        onLend = { paise, name, days ->
                            if (days != null && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            vm.lend(name, paise, days)
                            screen = "owed"
                        },
                        onAddCat = { type, name -> vm.addCategory(type, name) },
                        onRemoveCat = { type, name -> vm.removeCategory(type, name) },
                    )
                }
                "history" -> HistoryScreen(list) { vm.remove(it) }
                "owed" -> OwedScreen(loans) { vm.received(it) }
                "report" -> ReportScreen(list) {
                    exporter.launch("Kharcha-" + SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) + ".xlsx")
                }
                else -> HomeScreen(
                    list, loans, budget,
                    onAdd = { addMode = "exp"; addCat = null; screen = "add" },
                    onHistory = { screen = "history" },
                    onBudget = { showBudget = true },
                    onBalance = { showBalance = true },
                    onOwed = { screen = "owed" },
                )
            }
        }
        if (screen != "add") NavBar(screen) { screen = it }
    }

    if (showBudget) BudgetDialog(budget, { showBudget = false }) { vm.setBudget(it); showBudget = false }
    if (showBalance) BalanceDialog(list.sumOf { it.paise }, { showBalance = false }) { vm.setBalance(it); showBalance = false }
}

@Composable
private fun NavBar(current: String, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).border(3.dp, Cream)) {
        listOf("home" to "HOME", "history" to "HISTORY", "owed" to "OWED", "report" to "REPORT").forEach { (id, label) ->
            val on = current == id
            Box(
                Modifier.weight(1f).fillMaxHeight().clickable { go(id) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(5.dp).background(if (on) Accent else Ink))
                Mono(label, 12.sp, color = if (on) Cream else Muted, bold = true)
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

private fun shortDate(ts: Long): String = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(ts))

@Composable
private fun TxnRow(t: Txn, onDelete: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Mono(if (t.note.isBlank()) t.category else t.category + " Â· " + t.note, 15.sp, bold = true)
            Mono(dayLabel(t.ts), 12.sp, color = Muted)
        }
        Mono(
            (if (t.paise < 0) "âˆ’" else "+") + rupeesAbs(t.paise), 15.sp, bold = true,
            color = if (t.paise < 0) Expense else Income,
        )
        if (onDelete != null) {
            Box(Modifier.padding(start = 6.dp).size(44.dp).clickable { onDelete() }, contentAlignment = Alignment.Center) {
                Mono("âœ•", 16.sp, color = Muted, bold = true)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
}

// ---------------------------------------------------------------- Home

@Composable
private fun HomeScreen(
    list: List<Txn>, loans: List<Loan>, budget: Long,
    onAdd: () -> Unit, onHistory: () -> Unit, onBudget: () -> Unit, onBalance: () -> Unit, onOwed: () -> Unit,
) {
    val balance = list.sumOf { it.paise }
    val d = Repo.startOfDay()
    val m = Repo.startOfMonth()
    val spend = list.filter { it.paise < 0 && it.category !in Cats.nonSpend }
    val today = spend.filter { it.ts >= d }.sumOf { -it.paise }
    val month = spend.filter { it.ts >= m }.sumOf { -it.paise }
    val frac = if (budget > 0) min(1f, month.toFloat() / budget) else 0f
    val open = loans.filter { it.settledTs == null }
    val owed = open.sumOf { it.paise }

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(34.dp).nb(Accent, Cream, 3.dp), contentAlignment = Alignment.Center) {
                        Heading("â‚¹", 16.sp, color = Ink)
                    }
                    Heading("Kharcha", 22.sp)
                }
                Mono(SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date()).uppercase(), 13.sp, color = Muted, bold = true)
            }
        }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Mono("BALANCE", 12.sp, color = Muted, bold = true)
                        Box(Modifier.clickable { onBalance() }.padding(vertical = 6.dp, horizontal = 2.dp)) {
                            Mono("âœŽ SET BALANCE", 12.sp, color = Accent, bold = true)
                        }
                    }
                    Heading(rupees(balance), if (rupees(balance).length > 9) 30.sp else 40.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("TODAY", 13.sp, color = Muted)
                        Mono("âˆ’" + rupeesAbs(today), 13.sp, color = Expense, bold = true)
                    }
                    if (owed > 0) {
                        Row(Modifier.fillMaxWidth().clickable { onOwed() }, horizontalArrangement = Arrangement.SpaceBetween) {
                            Mono("OWED TO YOU â†’", 13.sp, color = Accent, bold = true)
                            Mono(rupeesAbs(owed) + " Â· " + open.size + (if (open.size == 1) " person" else " people"), 13.sp, color = Accent, bold = true)
                        }
                    }
                    Column(Modifier.clickable { onBudget() }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Mono("MONTH BUDGET âœŽ", 12.sp, color = Muted)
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
                Box(Modifier.clickable { onHistory() }.padding(vertical = 10.dp)) { Mono("SEE ALL â†’", 13.sp, color = Accent, bold = true) }
            }
        }
        if (list.isEmpty()) item { Mono("Nothing yet. Tap + ADD EXPENSE to log your first one.", 13.sp, color = Muted) }
        items(list.take(6), key = { it.id }) { TxnRow(it) }
    }
}

// ---------------------------------------------------------------- History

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

// ---------------------------------------------------------------- Owed

@Composable
private fun OwedScreen(loans: List<Loan>, onReceived: (Loan) -> Unit) {
    var pending by remember { mutableStateOf<Loan?>(null) }
    val now = System.currentTimeMillis()
    val open = loans.filter { it.settledTs == null }.sortedBy { it.dueTs ?: Long.MAX_VALUE }
    val done = loans.filter { it.settledTs != null }
    val total = open.sumOf { it.paise }

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Heading("Owed to you", 26.sp) }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("TOTAL TO COLLECT", 12.sp, color = Muted, bold = true)
                    Heading(rupees(total), 36.sp)
                    Mono(open.size.toString() + (if (open.size == 1) " person" else " people"), 13.sp, color = Muted)
                }
            }
        }
        if (open.isEmpty()) {
            item { Mono("Nobody owes you anything. When you pay for someone, choose LENT on the Add screen.", 13.sp, color = Muted) }
        }
        items(open, key = { "o" + it.id }) { l ->
            val overdue = l.dueTs != null && l.dueTs <= now
            Column(Modifier.fillMaxWidth().nb(CardBg, null, border = 2.dp).padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Mono(l.name, 16.sp, bold = true, modifier = Modifier.weight(1f))
                    Heading(rupees(l.paise), 16.sp)
                }
                Mono(
                    "Lent " + shortDate(l.createdTs) + " Â· " + when {
                        l.dueTs == null -> "no alert"
                        overdue -> "was due " + shortDate(l.dueTs)
                        else -> "alert " + shortDate(l.dueTs)
                    },
                    12.sp, color = if (overdue) Expense else Muted,
                )
                Box(
                    Modifier.fillMaxWidth().height(44.dp).nb(Accent, null, border = 2.dp).clickable { pending = l },
                    contentAlignment = Alignment.Center,
                ) { Mono("âœ“ RECEIVED", 13.sp, color = Ink, bold = true) }
            }
        }
        if (done.isNotEmpty()) {
            item { Heading("Settled", 14.sp) }
            items(done, key = { "d" + it.id }) { l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Mono(l.name, 14.sp, color = Muted, bold = true)
                        Mono("Received " + shortDate(l.settledTs ?: l.createdTs), 12.sp, color = Muted)
                    }
                    Mono(rupees(l.paise), 14.sp, color = Muted)
                }
            }
        }
    }

    pending?.let { l ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Money received?") },
            text = { Text(l.name + " paid you back " + rupees(l.paise) + ". It will be added back to your balance and the alert will stop.") },
            confirmButton = { TextButton({ onReceived(l); pending = null }) { Text("YES, RECEIVED") } },
            dismissButton = { TextButton({ pending = null }) { Text("NOT YET") } },
        )
    }
}

// ---------------------------------------------------------------- Reports

@Composable
private fun ReportScreen(list: List<Txn>, onExport: () -> Unit) {
    var period by rememberSaveable { mutableStateOf("MONTH") }
    val p = Period.valueOf(period)
    val cur = Report.summarize(list, p, 0)
    val cats = Report.byCategory(list, p, 0)
    val past = (1..6).map { Report.summarize(list, p, it) }
    val maxCat = cats.firstOrNull()?.second ?: 1L

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Heading("Reports", 26.sp) }
        item {
            Row(Modifier.border(3.dp, Cream)) {
                Period.entries.forEach { x ->
                    val on = x == p
                    Box(
                        Modifier.weight(1f).height(42.dp).background(if (on) Cream else Ink).clickable { period = x.name },
                        contentAlignment = Alignment.Center,
                    ) { Mono(x.label, 13.sp, color = if (on) Ink else Cream, bold = true) }
                }
            }
        }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Mono(cur.label.uppercase(), 12.sp, color = Muted, bold = true)
                    Mono("SPENT", 12.sp, color = Muted)
                    Heading(rupees(cur.spent), if (rupees(cur.spent).length > 9) 28.sp else 36.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("INCOME", 13.sp, color = Muted)
                        Mono("+" + rupeesAbs(cur.income), 13.sp, color = Income, bold = true)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("NET", 13.sp, color = Muted)
                        Mono((if (cur.net < 0) "âˆ’" else "+") + rupeesAbs(cur.net), 13.sp, color = if (cur.net < 0) Expense else Income, bold = true)
                    }
                }
            }
        }
        item { Heading("Where it went", 14.sp) }
        if (cats.isEmpty()) item { Mono("No spending in this period yet.", 13.sp, color = Muted) }
        items(cats, key = { "c" + it.first }) { (name, amt) ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Mono(name, 13.sp, bold = true)
                    Mono(rupeesAbs(amt), 13.sp, bold = true)
                }
                Box(Modifier.fillMaxWidth().height(12.dp).border(2.dp, Cream)) {
                    Box(Modifier.fillMaxWidth(amt.toFloat() / maxCat).fillMaxHeight().background(Accent))
                }
            }
        }
        item { Heading("Earlier", 14.sp) }
        items(past, key = { "p" + it.from }) { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Mono(s.label, 13.sp, color = Muted)
                Mono(rupeesAbs(s.spent), 13.sp, bold = true)
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NbButton("EXPORT TO EXCEL", onExport, Modifier.fillMaxWidth())
                Mono("Saves an .xlsx file with every entry, plus weekly, monthly and yearly totals, category totals and who owes you.", 12.sp, color = Muted)
            }
        }
    }
}

// ---------------------------------------------------------------- Add

@Composable
private fun CatChip(label: String, on: Boolean, modifier: Modifier, onTap: () -> Unit, onLong: (() -> Unit)? = null) {
    Box(
        modifier.height(44.dp).nb(if (on) Cream else CardBg, null, border = 2.dp)
            .pointerInput(label) { detectTapGestures(onLongPress = { onLong?.invoke() }, onTap = { onTap() }) },
        contentAlignment = Alignment.Center,
    ) { Mono(label.uppercase(), 11.sp, color = if (on) Ink else Cream, bold = true) }
}

@Composable
private fun NbField(value: String, onChange: (String) -> Unit, hint: String, caps: KeyboardCapitalization, focus: androidx.compose.ui.focus.FocusManager) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Mono(hint, 14.sp, color = Muted) },
        textStyle = TextStyle(fontFamily = Mono, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Cream),
        shape = RectangleShape,
        keyboardOptions = KeyboardOptions(capitalization = caps, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Accent, unfocusedBorderColor = Cream, cursorColor = Accent,
            focusedContainerColor = CardBg, unfocusedContainerColor = CardBg,
        ),
    )
}

@Composable
private fun AddScreen(
    startMode: String,
    startCat: String?,
    names: List<String>,
    customExp: List<String>,
    customInc: List<String>,
    onBack: () -> Unit,
    onSave: (Long, String, String) -> Unit,
    onLend: (Long, String, Int?) -> Unit,
    onAddCat: (String, String) -> Unit,
    onRemoveCat: (String, String) -> Unit,
) {
    var mode by remember { mutableStateOf(startMode) }
    var cat by remember { mutableStateOf(startCat ?: if (startMode == "inc") "Salary" else "Food") }
    var amt by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var who by remember { mutableStateOf("") }
    var days by remember { mutableStateOf<Int?>(3) }
    var showNew by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current

    val typeKey = if (mode == "inc") "inc" else "exp"
    val custom = if (mode == "inc") customInc else customExp
    val cats = (if (mode == "inc") Cats.income else Cats.expense) + custom
    val paise = runCatching { parsePaise(amt) }.getOrDefault(0L)
    val canSave = paise > 0 && (mode != "lent" || who.isNotBlank())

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
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val fixed = when (mode) { "lent" -> 700.dp; else -> 630.dp + (if (cats.size >= 8) 52.dp * ((cats.size + 1) / 4 - 1) else 0.dp) }
        val amountH = if (maxHeight - fixed > 90.dp) maxHeight - fixed else 90.dp

        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.height(44.dp).clickable { onBack() }.padding(end = 8.dp), contentAlignment = Alignment.CenterStart) {
                    Mono("â† BACK", 14.sp, bold = true)
                }
                Row(Modifier.border(3.dp, Cream)) {
                    listOf("exp" to "EXPENSE", "inc" to "INCOME", "lent" to "LENT").forEach { (m, label) ->
                        val on = mode == m
                        Box(
                            Modifier.height(40.dp).background(if (on) Cream else Ink).clickable {
                                mode = m
                                if (m == "exp") cat = "Food"
                                if (m == "inc") cat = "Salary"
                            }.padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) { Mono(label, 12.sp, color = if (on) Ink else Cream, bold = true) }
                    }
                }
            }

            Column(Modifier.fillMaxWidth().height(amountH), verticalArrangement = Arrangement.Bottom) {
                Mono(if (mode == "lent") "YOU PAID FOR SOMEONE" else "AMOUNT", 12.sp, color = Muted, bold = true)
                Heading(
                    "â‚¹$shown",
                    when { shown.length <= 6 -> 52.sp; shown.length <= 8 -> 42.sp; else -> 32.sp },
                    color = if (amt.isEmpty()) Muted else Cream,
                )
            }

            if (mode == "lent") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("WHO OWES YOU?", 12.sp, color = Muted, bold = true)
                    NbField(who, { if (it.length <= 24) who = it }, "Type a name, e.g. Rahul", KeyboardCapitalization.Words, focus)
                    if (names.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            names.forEach { n ->
                                CatChip(n, who == n, Modifier.width(96.dp), { who = n })
                            }
                        }
                    }
                    Mono("REMIND ME TO ASK", 12.sp, color = Muted, bold = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf<Pair<String, Int?>>("TOMORROW" to 1, "3 DAYS" to 3, "1 WEEK" to 7, "NO ALERT" to null).forEach { (label, d) ->
                            CatChip(label, days == d, Modifier.weight(1f), { days = d })
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("CATEGORY", 12.sp, color = Muted, bold = true)
                    val builtInCount = (if (mode == "inc") Cats.income else Cats.expense).size
                    (cats + "+ NEW").chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { c ->
                                val isNew = c == "+ NEW"
                                val isCustom = !isNew && cats.indexOf(c) >= builtInCount
                                CatChip(
                                    c, !isNew && c == cat, Modifier.weight(1f),
                                    onTap = { if (isNew) { newName = ""; showNew = true } else cat = c },
                                    onLong = if (isCustom) ({ removing = c }) else null,
                                )
                            }
                            repeat(4 - row.size) { Box(Modifier.weight(1f)) }
                        }
                    }
                    NbField(note, { if (it.length <= 40) note = it }, "Note (optional)", KeyboardCapitalization.Sentences, focus)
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
                when {
                    paise <= 0 -> when (mode) { "inc" -> "SAVE INCOME"; "lent" -> "SAVE LENT"; else -> "SAVE EXPENSE" }
                    mode == "lent" -> "LEND " + rupees(paise)
                    mode == "inc" -> "SAVE +" + rupees(paise)
                    else -> "SAVE âˆ’" + rupees(paise)
                },
                {
                    focus.clearFocus()
                    when (mode) {
                        "lent" -> onLend(paise, who.trim(), days)
                        "inc" -> onSave(paise, cat, note)
                        else -> onSave(-paise, cat, note)
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = canSave,
            )
        }
    }

    if (showNew) {
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("New category") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 10) newName = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Pets (max 10 letters)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                TextButton({
                    val n = newName.trim()
                    if (n.isNotEmpty()) { onAddCat(typeKey, n); cat = n }
                    showNew = false
                }) { Text("ADD") }
            },
            dismissButton = { TextButton({ showNew = false }) { Text("CANCEL") } },
        )
    }
    removing?.let { r ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove \"$r\"?") },
            text = { Text("Entries already saved under it keep the name.") },
            confirmButton = { TextButton({ onRemoveCat(typeKey, r); if (cat == r) cat = "Other"; removing = null }) { Text("REMOVE") } },
            dismissButton = { TextButton({ removing = null }) { Text("KEEP") } },
        )
    }
}

// ---------------------------------------------------------------- Dialogs

@Composable
private fun BudgetDialog(current: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf((current / 100).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Monthly budget (â‚¹)") },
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

@Composable
private fun BalanceDialog(current: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf(BigDecimal.valueOf(current, 2).stripTrailingZeros().toPlainString()) }
    val ok = Regex("^-?\\d{0,9}(\\.\\d{0,2})?$")
    val value = text.toBigDecimalOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Set your balance (â‚¹)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Type the amount you actually have right now. Kharcha saves the difference as an \"Adjust\" entry, so your history still adds up.")
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> if (ok.matches(v)) text = v },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton({ if (value != null) onSave(value.movePointRight(2).toLong()) }, enabled = value != null) { Text("SAVE") }
        },
        dismissButton = { TextButton(onDismiss) { Text("CANCEL") } },
    )
}
