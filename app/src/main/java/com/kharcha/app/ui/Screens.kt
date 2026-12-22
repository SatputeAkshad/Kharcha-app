package com.kharcha.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.provider.ContactsContract
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.kharcha.app.Launch
import com.kharcha.app.MainVm
import com.kharcha.app.data.Cats
import com.kharcha.app.data.Loan
import com.kharcha.app.data.Period
import com.kharcha.app.data.Person
import com.kharcha.app.data.Report
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Txn
import com.kharcha.app.data.Xlsx
import com.kharcha.app.groupedInput
import com.kharcha.app.sync.Cloud
import com.kharcha.app.sync.Sync
import com.kharcha.app.parsePaise
import com.kharcha.app.reminder.Reminders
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
    val syncStatus by vm.syncStatus.collectAsState()
    val authMessage by vm.authMessage.collectAsState()
    val authBusy by vm.authBusy.collectAsState()
    val cloudReady by vm.cloudReady.collectAsState()
    var screen by rememberSaveable { mutableStateOf("home") }
    var addMode by rememberSaveable { mutableStateOf("exp") }
    var addCat by rememberSaveable { mutableStateOf<String?>(null) }
    var addCash by rememberSaveable { mutableStateOf(false) }
    var showCashSet by remember { mutableStateOf(false) }
    var showWithdraw by remember { mutableStateOf(false) }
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
                "add" -> key(addMode, addCat, addCash) {
                    AddScreen(
                        startMode = addMode,
                        startCat = addCat,
                        startCash = addCash,
                        names = loans.map { it.name }.distinct().take(6),
                        customExp = customExp,
                        customInc = customInc,
                        onBack = { screen = "home" },
                        onSave = { paise, cat, note, cash -> vm.add(paise, cat, note, cash); screen = if (cash) "cash" else "home" },
                        myName = Repo.myName(ctx),
                        onSplit = { total, cat, note, people, includeMe, days, myName ->
                            if (days != null && Build.VERSION.SDK_INT >= 33 &&
                                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            vm.split(total, cat, note, people, includeMe, days, myName)
                            screen = "owed"
                        },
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
                "cash" -> CashScreen(
                    list,
                    onSpend = { addMode = "exp"; addCat = null; addCash = true; screen = "add" },
                    onSetCash = { showCashSet = true },
                    onWithdraw = { showWithdraw = true },
                    onDelete = { vm.remove(it) },
                )
                "owed" -> OwedScreen(loans) { vm.received(it) }
                "report" -> ReportScreen(list) {
                    exporter.launch("Kharcha-" + SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).format(Date()) + ".xlsx")
                }
                "account" -> AccountScreen(
                    status = syncStatus, message = authMessage, busy = authBusy,
                    configured = cloudReady, onConnect = { u, k -> vm.connect(u, k) },
                    onBack = { screen = "home" },
                    onSignIn = { e, p -> vm.signIn(e, p) },
                    onSignUp = { e, p -> vm.signUp(e, p) },
                    onSyncNow = { vm.syncNow() },
                    onSignOut = { vm.signOut() },
                )
                else -> HomeScreen(
                    list, loans, budget,
                    onAdd = { addMode = "exp"; addCat = null; addCash = false; screen = "add" },
                    onCash = { screen = "cash" },
                    onHistory = { screen = "history" },
                    onBudget = { showBudget = true },
                    onBalance = { showBalance = true },
                    onOwed = { screen = "owed" },
                    onAccount = { screen = "account" },
                )
            }
        }
        if (screen != "add") NavBar(screen) { screen = it }
    }

    if (showBudget) BudgetDialog(budget, { showBudget = false }) { vm.setBudget(it); showBudget = false }
    if (showBalance) BalanceDialog(list.filter { !it.cash }.sumOf { it.paise }, { showBalance = false }) { vm.setBalance(it); showBalance = false }
    if (showCashSet) BalanceDialog(
        list.filter { it.cash }.sumOf { it.paise }, { showCashSet = false },
        title = "Set your cash (₹)",
        blurb = "Type the cash you actually have in hand right now. Kharcha saves the difference as an \"Adjust\" entry in your cash.",
    ) { vm.setCash(it); showCashSet = false }
    if (showWithdraw) WithdrawDialog({ showWithdraw = false }) { vm.withdraw(it); showWithdraw = false }
}

@Composable
private fun NavBar(current: String, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().height(64.dp).border(3.dp, Cream)) {
        listOf("home" to "Home", "history" to "History", "cash" to "Cash", "owed" to "Owed", "report" to "Report").forEach { (id, label) ->
            val on = current == id
            Box(
                Modifier.weight(1f).fillMaxHeight().tap { go(id) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(5.dp).background(if (on) Accent else Ink))
                Mono(label, Type.small, color = if (on) Cream else Muted, bold = true)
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
private fun timeOf(ts: Long): String = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(ts)).lowercase()

@Composable
private fun TxnRow(t: Txn, sub: String, onDelete: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Mono(if (t.note.isBlank()) t.category else t.category + ", " + t.note, Type.body, bold = true)
            Mono(sub, Type.small, color = Muted)
        }
        Mono(
            (if (t.paise < 0) "−" else "+") + rupeesAbs(t.paise), Type.body, bold = true,
            color = if (t.paise < 0) Expense else Income,
        )
        if (onDelete != null) {
            Box(
                Modifier.padding(start = 4.dp).size(48.dp).tap { onDelete() }
                    .semantics { contentDescription = "Delete this entry" },
                contentAlignment = Alignment.Center,
            ) { CrossIcon(Muted) }
        }
    }
    Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
}

// ---------------------------------------------------------------- Home

@Composable
private fun HomeScreen(
    list: List<Txn>, loans: List<Loan>, budget: Long,
    onAdd: () -> Unit, onCash: () -> Unit, onHistory: () -> Unit, onBudget: () -> Unit, onBalance: () -> Unit, onOwed: () -> Unit,
    onAccount: () -> Unit,
) {
    val balance = list.filter { !it.cash }.sumOf { it.paise }
    val cashInHand = list.filter { it.cash }.sumOf { it.paise }
    val d = Repo.startOfDay()
    val m = Repo.startOfMonth()
    val spend = list.filter { it.paise < 0 && it.category !in Cats.nonSpend }
    val today = spend.filter { it.ts >= d }.sumOf { -it.paise }
    val month = spend.filter { it.ts >= m }.sumOf { -it.paise }
    val frac = if (budget > 0) min(1f, month.toFloat() / budget) else 0f
    val open = loans.filter { it.settledTs == null }
    val owed = open.sumOf { it.paise }

    // The balance counts to its new value whenever an entry changes it.
    val anim = remember { Animatable(balance.toFloat()) }
    LaunchedEffect(balance) { anim.animateTo(balance.toFloat(), tween(450)) }
    val shown = rupees(if (anim.isRunning) anim.value.toLong() else balance)

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 16.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(34.dp).nb(Accent, Cream, 3.dp), contentAlignment = Alignment.Center) {
                        Heading("₹", 16.sp, color = Ink)
                    }
                    Heading("Kharcha", 22.sp)
                }
                LinkText("Account", onAccount, size = Type.small)
            }
        }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(
                    Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(horizontal = 18.dp).padding(top = 6.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Mono("Balance", Type.small, color = Muted, bold = true)
                        LinkText("Set balance", onBalance, size = Type.small)
                    }
                    Heading(shown, if (shown.length > 9) 30.sp else Type.display)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("Spent today", Type.body, color = Muted)
                        Mono("−" + rupeesAbs(today), Type.body, color = Expense, bold = true)
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).tap { onCash() },
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Mono("Cash in hand", Type.body, color = Cream, bold = true, underline = true)
                        Mono(rupees(cashInHand), Type.body, color = Cream, bold = true)
                    }
                    if (owed > 0) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).tap { onOwed() },
                            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Mono("Owed to you", Type.body, color = Accent, bold = true, underline = true)
                            Mono(rupeesAbs(owed) + " from " + open.size + (if (open.size == 1) " person" else " people"), Type.body, color = Accent, bold = true)
                        }
                    }
                    Column(Modifier.tap { onBudget() }.semantics { contentDescription = "Change monthly budget" }, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Mono("Budget", Type.small, color = Muted)
                                Mono("Change", Type.small, color = Accent, bold = true, underline = true)
                            }
                            Mono(rupeesAbs(month) + " of " + rupeesAbs(budget), Type.small, color = Muted)
                        }
                        Box(Modifier.fillMaxWidth().height(16.dp).border(2.dp, Cream)) {
                            Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(if (frac > 0.85f) Expense else Accent))
                        }
                    }
                }
            }
        }
        item { NbButton("Add expense", onAdd, Modifier.fillMaxWidth()) }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Heading("Recent", Type.section)
                LinkText("See all", onHistory)
            }
        }
        if (list.isEmpty()) item { Mono("Nothing here yet. Tap Add expense to log your first one.", Type.body, color = Muted) }
        items(list.take(6), key = { it.id }) { TxnRow(it, dayLabel(it.ts) + (if (it.cash) ", cash" else "")) }
    }
}

// ---------------------------------------------------------------- History

@Composable
private fun HistoryScreen(list: List<Txn>, onDelete: (Txn) -> Unit) {
    var pending by remember { mutableStateOf<Txn?>(null) }
    // Entries come newest first; group them by calendar day and show what was spent each day.
    val groups = remember(list) {
        val out = LinkedHashMap<String, MutableList<Txn>>()
        list.forEach { t -> out.getOrPut(dayLabel(t.ts)) { mutableListOf() }.add(t) }
        out
    }
    LazyColumn(
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 24.dp),
    ) {
        item { Heading("History", Type.title, Modifier.padding(bottom = 8.dp)) }
        if (list.isEmpty()) item { Mono("No entries yet.", Type.body, color = Muted) }
        groups.forEach { (label, rows) ->
            val spent = rows.filter { it.paise < 0 && it.category !in Cats.nonSpend }.sumOf { -it.paise }
            item(key = "h$label") {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Mono(label, Type.small, color = Muted, bold = true)
                    if (spent > 0) Mono("Spent " + rupeesAbs(spent), Type.small, color = Muted)
                }
            }
            items(rows, key = { it.id }) { t -> TxnRow(t, timeOf(t.ts) + (if (t.cash) ", cash" else "")) { pending = t } }
        }
    }
    pending?.let { t ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Delete this entry?") },
            text = { Text(t.category + "  " + rupees(t.paise)) },
            confirmButton = { TextButton({ onDelete(t); pending = null }) { Text("Delete") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------- Cash

@Composable
private fun CashScreen(
    list: List<Txn>,
    onSpend: () -> Unit, onSetCash: () -> Unit, onWithdraw: () -> Unit, onDelete: (Txn) -> Unit,
) {
    var pending by remember { mutableStateOf<Txn?>(null) }
    val rows = list.filter { it.cash }
    val inHand = rows.sumOf { it.paise }
    val m = Repo.startOfMonth()
    val spentMonth = rows.filter { it.paise < 0 && it.category !in Cats.nonSpend && it.ts >= m }.sumOf { -it.paise }

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Heading("Cash", Type.title) }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Cream, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Mono("Cash in hand", Type.small, color = Muted, bold = true)
                    Heading(rupees(inHand), if (rupees(inHand).length > 9) 30.sp else 36.sp)
                    Mono("Spent in cash this month  " + rupeesAbs(spentMonth), Type.body, color = Muted)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        LinkText("Set cash", onSetCash, size = Type.small)
                        LinkText("Withdraw from bank", onWithdraw, size = Type.small)
                    }
                }
            }
        }
        item { NbButton("Add cash expense", onSpend, Modifier.fillMaxWidth()) }
        item { Mono("Cash spending also counts in your history, budget and reports.", Type.small, color = Muted) }
        item { Heading("Cash entries", Type.section) }
        if (rows.isEmpty()) item { Mono("No cash entries yet. Tap Set cash to say how much you have, or Withdraw from bank when you take money out.", Type.body, color = Muted) }
        items(rows, key = { it.id }) { t -> TxnRow(t, dayLabel(t.ts) + ", " + timeOf(t.ts)) { pending = t } }
    }
    pending?.let { t ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Delete this entry?") },
            text = { Text(t.category + "  " + rupees(t.paise)) },
            confirmButton = { TextButton({ onDelete(t); pending = null }) { Text("Delete") } },
            dismissButton = { TextButton({ pending = null }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------- Owed

@Composable
private fun OwedScreen(loans: List<Loan>, onReceived: (Loan) -> Unit) {
    val ctx = LocalContext.current
    var pending by remember { mutableStateOf<Loan?>(null) }
    val now = System.currentTimeMillis()
    val open = loans.filter { it.settledTs == null }.sortedBy { it.dueTs ?: Long.MAX_VALUE }
    val done = loans.filter { it.settledTs != null }
    val total = open.sumOf { it.paise }

    LazyColumn(
        contentPadding = PaddingValues(20.dp, 20.dp, 20.dp, 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Heading("Owed to you", Type.title) }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("Total to collect", Type.small, color = Muted, bold = true)
                    Heading(rupees(total), 36.sp)
                    Mono(open.size.toString() + (if (open.size == 1) " person" else " people"), Type.body, color = Muted)
                }
            }
        }
        if (open.isEmpty()) {
            item { Mono("Nobody owes you anything. When you pay for someone, choose Lent on the Add screen.", Type.body, color = Muted) }
        }
        items(open, key = { "o" + it.id }) { l ->
            val overdue = l.dueTs != null && l.dueTs <= now
            Column(Modifier.fillMaxWidth().nb(CardBg, null, border = 2.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Mono(l.name, 17.sp, bold = true, modifier = Modifier.weight(1f))
                    Heading(rupees(l.paise), Type.section)
                }
                Mono(
                    "Lent " + shortDate(l.createdTs) + when {
                        l.dueTs == null -> ", no reminder"
                        overdue -> ", was due " + shortDate(l.dueTs)
                        else -> ", reminder " + shortDate(l.dueTs)
                    },
                    Type.small, color = if (overdue) Expense else Muted,
                )
                if (l.phone.isNotBlank()) Mono(l.phone, Type.small, color = Muted)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (l.phone.isNotBlank()) {
                        Box(
                            Modifier.weight(1f).height(48.dp).border(2.dp, Cream).tap {
                                runCatching { ctx.startActivity(Reminders.smsIntent(ctx, l)) }
                            },
                            contentAlignment = Alignment.Center,
                        ) { Mono("Send reminder", Type.small, color = Cream, bold = true) }
                    }
                    Box(
                        Modifier.weight(1f).height(48.dp).nb(Accent, null, border = 2.dp).tap { pending = l },
                        contentAlignment = Alignment.Center,
                    ) { Mono("Mark as received", Type.small, color = Ink, bold = true) }
                }
            }
        }
        if (done.isNotEmpty()) {
            item { Heading("Settled", Type.section, Modifier.padding(top = 8.dp)) }
            items(done, key = { "d" + it.id }) { l ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Mono(l.name, Type.body, color = Muted, bold = true)
                        Mono("Received " + shortDate(l.settledTs ?: l.createdTs), Type.small, color = Muted)
                    }
                    Mono(rupees(l.paise), Type.body, color = Muted)
                }
            }
        }
    }

    pending?.let { l ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Money received?") },
            text = { Text(l.name + " paid you back " + rupees(l.paise) + ". It will be added back to your balance and the reminder will stop.") },
            confirmButton = { TextButton({ onReceived(l); pending = null }) { Text("Yes, received") } },
            dismissButton = { TextButton({ pending = null }) { Text("Not yet") } },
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
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item { Heading("Reports", Type.title) }
        item {
            Row(Modifier.border(3.dp, Cream)) {
                Period.entries.forEach { x ->
                    val on = x == p
                    Box(
                        Modifier.weight(1f).height(48.dp).background(if (on) Cream else Ink).tap { period = x.name },
                        contentAlignment = Alignment.Center,
                    ) { Mono(x.label, Type.body, color = if (on) Ink else Cream, bold = true) }
                }
            }
        }
        item {
            Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Mono(cur.label, Type.small, color = Muted, bold = true)
                    Heading(rupees(cur.spent), if (rupees(cur.spent).length > 9) 28.sp else 36.sp)
                    Mono("spent", Type.small, color = Muted)
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("Income", Type.body, color = Muted)
                        Mono("+" + rupeesAbs(cur.income), Type.body, color = Income, bold = true)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Mono("Net", Type.body, color = Muted)
                        Mono((if (cur.net < 0) "−" else "+") + rupeesAbs(cur.net), Type.body, color = if (cur.net < 0) Expense else Income, bold = true)
                    }
                }
            }
        }
        item { Heading("Where it went", Type.section) }
        if (cats.isEmpty()) item { Mono("No spending in this period yet.", Type.body, color = Muted) }
        items(cats, key = { "c" + it.first }) { (name, amt) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Mono(name, Type.body, bold = true)
                    Mono(rupeesAbs(amt), Type.body, bold = true)
                }
                Box(Modifier.fillMaxWidth().height(12.dp).border(2.dp, Cream)) {
                    Box(Modifier.fillMaxWidth(amt.toFloat() / maxCat).fillMaxHeight().background(Accent))
                }
            }
        }
        item { Heading("Earlier", Type.section) }
        items(past, key = { "p" + it.from }) { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Mono(s.label, Type.body, color = Muted)
                Mono(rupeesAbs(s.spent), Type.body, bold = true)
            }
            Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NbButton("Export to Excel", onExport, Modifier.fillMaxWidth())
                Mono("Saves an .xlsx file with every entry, weekly, monthly and yearly totals, category totals, and who owes you.", Type.small, color = Muted)
            }
        }
    }
}

// ---------------------------------------------------------------- Add

@Composable
private fun CatChip(label: String, on: Boolean, modifier: Modifier, onTap: () -> Unit, onLong: (() -> Unit)? = null) {
    Box(
        modifier.height(48.dp).nb(if (on) Cream else CardBg, null, border = 2.dp)
            .pointerInput(label) { detectTapGestures(onLongPress = { onLong?.invoke() }, onTap = { onTap() }) },
        contentAlignment = Alignment.Center,
    ) { Mono(label, Type.chip, color = if (on) Ink else Cream, bold = true) }
}

@Composable
private fun NbField(
    value: String, onChange: (String) -> Unit, hint: String, caps: KeyboardCapitalization, focus: FocusManager,
    keyboardType: KeyboardType = KeyboardType.Text, password: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Mono(hint, Type.body, color = Muted) },
        textStyle = TextStyle(fontFamily = Mono, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Cream),
        shape = RectangleShape,
        keyboardOptions = KeyboardOptions(capitalization = caps, keyboardType = keyboardType, imeAction = ImeAction.Done),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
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
    startCash: Boolean,
    names: List<String>,
    customExp: List<String>,
    customInc: List<String>,
    onBack: () -> Unit,
    onSave: (Long, String, String, Boolean) -> Unit,
    myName: String,
    onSplit: (Long, String, String, List<Person>, Boolean, Int?, String) -> Unit,
    onLend: (Long, String, Int?) -> Unit,
    onAddCat: (String, String) -> Unit,
    onRemoveCat: (String, String) -> Unit,
) {
    var mode by remember { mutableStateOf(startMode) }
    var cat by remember { mutableStateOf(startCat ?: if (startMode == "inc") "Salary" else "Food") }
    var cash by remember { mutableStateOf(startCash) }
    val people = remember { mutableStateListOf<Person>() }
    var includeMe by remember { mutableStateOf(true) }
    var nameField by remember { mutableStateOf(myName) }
    var showPerson by remember { mutableStateOf(false) }
    var pName by remember { mutableStateOf("") }
    var pPhone by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    // The system contact picker hands back just the contact you tap, so Kharcha never needs access to your whole address book.
    val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data
        if (r.resultCode == Activity.RESULT_OK && uri != null) {
            runCatching {
                ctx.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null, null, null,
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val n = (c.getString(0) ?: "").trim().take(24)
                        val num = (c.getString(1) ?: "").filter { it.isDigit() || it == '+' }
                        if (n.isNotEmpty()) people.add(Person(n, num))
                    }
                }
            }
        }
    }
    var amt by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var who by remember { mutableStateOf("") }
    var days by remember { mutableStateOf<Int?>(3) }
    var showNew by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var removing by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current

    val typeKey = if (mode == "inc") "inc" else "exp"
    val custom = if (mode == "inc") customInc else customExp
    val cats = (if (mode == "inc") Cats.income else Cats.expense) + custom
    val paise = runCatching { parsePaise(amt) }.getOrDefault(0L)
    val (eachShare, myShare) = Repo.shares(paise, people.size, includeMe)
    val canSave = when (mode) {
        "lent" -> paise > 0 && who.isNotBlank()
        "split" -> paise > 0 && people.isNotEmpty() && eachShare > 0
        else -> paise > 0
    }

    fun press(k: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        var a = amt
        when (k) {
            "Del" -> a = a.dropLast(1)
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
        val fixed = when (mode) { "lent" -> 730.dp; "split" -> 1100.dp; else -> 740.dp + (if (cats.size >= 8) 56.dp * ((cats.size + 1) / 4 - 1) else 0.dp) }
        val amountH = if (maxHeight - fixed > 90.dp) maxHeight - fixed else 90.dp

        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                LinkText("Back", onBack)
                Row(Modifier.border(3.dp, Cream)) {
                    listOf("exp" to "Expense", "inc" to "Income", "lent" to "Lent", "split" to "Split").forEach { (m, label) ->
                        val on = mode == m
                        Box(
                            Modifier.height(44.dp).background(if (on) Cream else Ink).tap {
                                mode = m
                                if (m == "exp") cat = "Food"
                                if (m == "inc") cat = "Salary"
                                if (m == "split") cat = "Food"
                            }.padding(horizontal = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) { Mono(label, Type.chip, color = if (on) Ink else Cream, bold = true) }
                    }
                }
            }

            Column(Modifier.fillMaxWidth().height(amountH), verticalArrangement = Arrangement.Bottom) {
                Mono(when (mode) { "lent" -> "You paid for someone"; "split" -> "Total you paid for everyone"; else -> "Amount" }, Type.small, color = Muted, bold = true)
                Heading(
                    "₹$shown",
                    when { shown.length <= 6 -> 52.sp; shown.length <= 8 -> 42.sp; else -> 32.sp },
                    color = if (amt.isEmpty()) Muted else Cream,
                )
            }

            if (mode != "lent" && mode != "split") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono(if (mode == "inc") "Received in" else "Paid with", Type.small, color = Muted, bold = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CatChip("Bank / UPI", !cash, Modifier.weight(1f), { cash = false })
                        CatChip("Cash", cash, Modifier.weight(1f), { cash = true })
                    }
                }
            }

            if (mode == "split") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("Split between", Type.small, color = Muted, bold = true)
                    people.forEachIndexed { i, p ->
                        val share = if (!includeMe && i == 0) eachShare + myShare else eachShare
                        Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Mono(p.name, Type.body, bold = true)
                                if (p.phone.isNotBlank()) Mono(p.phone, Type.small, color = Muted)
                            }
                            if (paise > 0) Mono(rupees(share), Type.body, bold = true, color = Accent)
                            Box(
                                Modifier.size(48.dp).tap { people.removeAt(i) }.semantics { contentDescription = "Remove " + p.name },
                                contentAlignment = Alignment.Center,
                            ) { CrossIcon(Muted) }
                        }
                        Box(Modifier.fillMaxWidth().height(2.dp).background(Line))
                    }
                    if (people.isEmpty()) Mono("Add the friends you paid for. You are counted in by default.", Type.small, color = Muted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CatChip("From contacts", false, Modifier.weight(1f), {
                            pickContact.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
                        })
                        CatChip("Type a name", false, Modifier.weight(1f), { pName = ""; pPhone = ""; showPerson = true })
                    }
                    CatChip(
                        if (includeMe) "I am in the split" else "I am not in the split", includeMe,
                        Modifier.fillMaxWidth(), { includeMe = !includeMe },
                    )
                    if (people.isNotEmpty() && paise > 0 && eachShare > 0) {
                        Mono(
                            "Each friend owes " + rupees(eachShare) + (if (includeMe) ". Your share is " + rupees(myShare) + "." else "."),
                            Type.small, color = Muted,
                        )
                    }
                    Mono("Remind them", Type.small, color = Muted, bold = true, modifier = Modifier.padding(top = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf<Pair<String, Int?>>("Tomorrow" to 1, "In 3 days" to 3, "In 1 week" to 7, "Never" to null).forEach { (label, d) ->
                            CatChip(label, days == d, Modifier.weight(1f), { days = d })
                        }
                    }
                    Mono("Your name in the message", Type.small, color = Muted, bold = true, modifier = Modifier.padding(top = 4.dp))
                    NbField(nameField, { if (it.length <= 20) nameField = it }, "e.g. Akshad", KeyboardCapitalization.Words, focus)
                }
            }

            if (mode == "lent") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("Who owes you", Type.small, color = Muted, bold = true)
                    NbField(who, { if (it.length <= 24) who = it }, "Name, e.g. Rahul", KeyboardCapitalization.Words, focus)
                    if (names.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            names.forEach { n -> CatChip(n, who == n, Modifier.width(96.dp), { who = n }) }
                        }
                    }
                    Mono("Remind me", Type.small, color = Muted, bold = true, modifier = Modifier.padding(top = 4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf<Pair<String, Int?>>("Tomorrow" to 1, "In 3 days" to 3, "In 1 week" to 7, "Never" to null).forEach { (label, d) ->
                            CatChip(label, days == d, Modifier.weight(1f), { days = d })
                        }
                    }
                }
            } else if (mode != "split" || includeMe) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("Category", Type.small, color = Muted, bold = true)
                    val builtInCount = (if (mode == "inc") Cats.income else Cats.expense).size
                    (cats + "+ New").chunked(4).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { c ->
                                val isNew = c == "+ New"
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
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "Del")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { k -> NbKey(k, Modifier.weight(1f)) { press(k) } }
                    }
                }
            }

            NbButton(
                when {
                    paise <= 0 -> when (mode) { "inc" -> "Save income"; "lent" -> "Lend"; "split" -> "Split"; else -> "Save expense" }
                    mode == "lent" -> "Lend " + rupees(paise)
                    mode == "split" -> "Split " + rupees(paise)
                    mode == "inc" -> "Save +" + rupees(paise)
                    else -> "Save −" + rupees(paise)
                },
                {
                    focus.clearFocus()
                    when (mode) {
                        "lent" -> onLend(paise, who.trim(), days)
                        "split" -> onSplit(paise, cat, note, people.toList(), includeMe, days, nameField.trim())
                        "inc" -> onSave(paise, cat, note, cash)
                        else -> onSave(-paise, cat, note, cash)
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = canSave,
            )
        }
    }

    if (showPerson) {
        AlertDialog(
            onDismissRequest = { showPerson = false },
            title = { Text("Add a friend") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pName, onValueChange = { if (it.length <= 24) pName = it }, singleLine = true,
                        placeholder = { Text("Name") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    )
                    OutlinedTextField(
                        value = pPhone, onValueChange = { v -> if (v.length <= 15 && v.all { it.isDigit() || it == '+' }) pPhone = v }, singleLine = true,
                        placeholder = { Text("Phone number (for the reminder)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                }
            },
            confirmButton = {
                TextButton({
                    if (pName.isNotBlank()) people.add(Person(pName.trim(), pPhone))
                    showPerson = false
                }, enabled = pName.isNotBlank()) { Text("Add") }
            },
            dismissButton = { TextButton({ showPerson = false }) { Text("Cancel") } },
        )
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
                    placeholder = { Text("e.g. Pets (up to 10 letters)") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
            },
            confirmButton = {
                TextButton({
                    val n = newName.trim()
                    if (n.isNotEmpty()) { onAddCat(typeKey, n); cat = n }
                    showNew = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton({ showNew = false }) { Text("Cancel") } },
        )
    }
    removing?.let { r ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove \"$r\"?") },
            text = { Text("Entries already saved under it keep the name.") },
            confirmButton = { TextButton({ onRemoveCat(typeKey, r); if (cat == r) cat = "Other"; removing = null }) { Text("Remove") } },
            dismissButton = { TextButton({ removing = null }) { Text("Keep") } },
        )
    }
}

// ---------------------------------------------------------------- Account

@Composable
private fun AccountScreen(
    status: Sync.Status,
    message: String?,
    busy: Boolean,
    configured: Boolean,
    onConnect: (String, String) -> Unit,
    onBack: () -> Unit,
    onSignIn: (String, String) -> Unit,
    onSignUp: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row { LinkText("Back", onBack) }
        Heading("Backup and sync", Type.title)

        when {
            !configured -> {
                var url by remember { mutableStateOf("") }
                var key by remember { mutableStateOf("") }
                Mono(
                    "Connect your own Supabase project to back up and sync. In Supabase, open Project Settings, then API, and copy the Project URL and the anon (publishable) key. Never paste the secret or service_role key.",
                    Type.body, color = Muted,
                )
                Mono("Project URL", Type.small, color = Muted, bold = true)
                NbField(url, { url = it.trim() }, "https://abcd.supabase.co", KeyboardCapitalization.None, focus, keyboardType = KeyboardType.Uri)
                Mono("Anon / publishable key", Type.small, color = Muted, bold = true)
                NbField(key, { key = it.trim() }, "Paste the key", KeyboardCapitalization.None, focus)
                if (message != null) Mono(message, Type.body, color = Expense)
                NbButton(
                    if (busy) "Checking…" else "Connect",
                    { focus.clearFocus(); onConnect(url, key) },
                    Modifier.fillMaxWidth(),
                    enabled = !busy && url.isNotBlank() && key.isNotBlank(),
                )
            }
            status.email != null -> {
                Box(Modifier.padding(end = 6.dp, bottom = 6.dp)) {
                    Column(Modifier.fillMaxWidth().nb(CardBg, Accent, 6.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Mono("Signed in as", Type.small, color = Muted, bold = true)
                        Mono(status.email, Type.body, bold = true)
                        Mono(
                            when {
                                status.busy -> "Syncing now…"
                                status.lastSyncMs > 0 -> "Last synced " + dayLabel(status.lastSyncMs).lowercase() + " at " + timeOf(status.lastSyncMs)
                                else -> "Not synced yet"
                            },
                            Type.small, color = Muted,
                        )
                        if (status.error != null) Mono(status.error, Type.small, color = Expense)
                    }
                }
                NbButton("Sync now", onSyncNow, Modifier.fillMaxWidth(), enabled = !status.busy)
                Mono(
                    "Your entries stay on this phone and work without internet. They are copied online whenever you have a connection, and appear on any device you sign in on.",
                    Type.small, color = Muted,
                )
                LinkText("Sign out", onSignOut)
                Mono("Signing out stops syncing. Nothing is deleted from this phone or from your online copy.", Type.small, color = Muted)
            }
            else -> {
                Mono(
                    "Sign in to keep your entries safe online and see them on all your devices.",
                    Type.body, color = Muted,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Mono("Email", Type.small, color = Muted, bold = true)
                    NbField(email, { email = it }, "you@example.com", KeyboardCapitalization.None, focus, keyboardType = KeyboardType.Email)
                    Mono("Password", Type.small, color = Muted, bold = true, modifier = Modifier.padding(top = 4.dp))
                    NbField(password, { password = it }, "At least 6 characters", KeyboardCapitalization.None, focus, keyboardType = KeyboardType.Password, password = true)
                }
                val ready = email.trim().contains("@") && password.length >= 6 && !busy
                NbButton(if (busy) "Please wait…" else "Sign in", { hint = null; focus.clearFocus(); onSignIn(email, password) }, Modifier.fillMaxWidth(), enabled = ready)
                LinkText("Create a new account", {
                    focus.clearFocus()
                    when {
                        busy -> {}
                        !email.trim().contains("@") -> hint = "Type your email address first."
                        password.length < 6 -> hint = "Choose a password with at least 6 characters."
                        else -> { hint = null; onSignUp(email, password) }
                    }
                })
                if (busy) Mono("Contacting your online backup…", Type.body, color = Accent)
                if (hint != null) Mono(hint!!, Type.body, color = Expense)
                if (message != null && hint == null) {
                    val good = message.startsWith("Account created") || message.startsWith("Connected")
                    Mono(message, Type.body, color = if (good) Accent else Expense)
                }
                Mono(
                    "Signing in with a different account than before uploads this phone's entries to that account.",
                    Type.small, color = Muted,
                )
            }
        }
    }
}

// ---------------------------------------------------------------- Dialogs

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
        confirmButton = { TextButton({ onSave(parsePaise(text.ifEmpty { "0" })) }) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BalanceDialog(
    current: Long, onDismiss: () -> Unit,
    title: String = "Set your balance (₹)",
    blurb: String = "Type the amount you actually have right now. Kharcha saves the difference as an \"Adjust\" entry, so your history still adds up.",
    onSave: (Long) -> Unit,
) {
    var text by remember { mutableStateOf(BigDecimal.valueOf(current, 2).stripTrailingZeros().toPlainString()) }
    val ok = Regex("^-?\\d{0,9}(\\.\\d{0,2})?$")
    val value = text.toBigDecimalOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(blurb)
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> if (ok.matches(v)) text = v },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton({ if (value != null) onSave(value.movePointRight(2).toLong()) }, enabled = value != null) { Text("Save") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun WithdrawDialog(onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    var text by remember { mutableStateOf("") }
    val ok = Regex("^\\d{0,8}(\\.\\d{0,2})?$")
    val value = text.toBigDecimalOrNull()
    val valid = value != null && value.signum() > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Withdraw from bank (₹)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Moves money from your bank / UPI balance into cash in hand. It is not counted as spending.")
                OutlinedTextField(
                    value = text,
                    onValueChange = { v -> if (ok.matches(v)) text = v },
                    singleLine = true,
                    placeholder = { Text("e.g. 2000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = { TextButton({ if (valid) onSave(value!!.movePointRight(2).toLong()) }, enabled = valid) { Text("Withdraw") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}
