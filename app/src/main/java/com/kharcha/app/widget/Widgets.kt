package com.kharcha.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kharcha.app.MainActivity
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Snapshot
import com.kharcha.app.rupees
import com.kharcha.app.rupeesAbs
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

private val Ink = Color(0xFF0E0E0F)
private val CardBg = Color(0xFF17171A)
private val Cream = Color(0xFFF5F1E8)
private val Muted = Color(0xFFA8A49A)
private val Accent = Color(0xFFFFD23F)
private val Expense = Color(0xFFFF8A7A)

object Widgets {
    suspend fun refresh(c: Context) {
        BalanceWidget().updateAll(c)
        AddWidget().updateAll(c)
        DashboardWidget().updateAll(c)
        QuickWidget().updateAll(c)
    }
}

private fun addIntent(c: Context, type: String, cat: String? = null): Intent =
    Intent(c, MainActivity::class.java)
        .setAction("kharcha.ADD.$type.${cat ?: ""}") // distinct action => distinct PendingIntent
        .putExtra("type", type)
        .also { if (cat != null) it.putExtra("cat", cat) }

private fun openIntent(c: Context): Intent =
    Intent(c, MainActivity::class.java).setAction("kharcha.OPEN")

private fun txt(size: Int, color: Color, bold: Boolean = true) = TextStyle(
    color = ColorProvider(color),
    fontSize = size.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontFamily = FontFamily.Monospace,
)

/** Cream border (3dp) around a filled, rounded body. */
@Composable
private fun Frame(modifier: GlanceModifier, bg: Color = CardBg, content: @Composable () -> Unit) {
    Box(modifier.background(ColorProvider(Cream)).cornerRadius(22.dp).padding(3.dp)) {
        Box(
            GlanceModifier.fillMaxSize().background(ColorProvider(bg)).cornerRadius(19.dp).padding(12.dp),
            content = { content() },
        )
    }
}

@Composable
private fun Pill(label: String, bg: Color, fg: Color, modifier: GlanceModifier, intent: Intent) {
    Box(
        modifier.height(40.dp).background(ColorProvider(Cream)).cornerRadius(12.dp).padding(2.dp)
            .clickable(actionStartActivity(intent)),
    ) {
        Box(
            GlanceModifier.fillMaxSize().background(ColorProvider(bg)).cornerRadius(10.dp),
            contentAlignment = Alignment.Center,
        ) { Text(label, style = txt(13, fg)) }
    }
}

// ---------- 2x2 Balance ----------
class BalanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s: Snapshot = Repo.snapshot(context)
        provideContent {
            Frame(GlanceModifier.fillMaxSize().clickable(actionStartActivity(openIntent(context)))) {
                Column(GlanceModifier.fillMaxSize()) {
                    Text("Balance", style = txt(12, Muted))
                    Spacer(GlanceModifier.defaultWeight())
                    Text(rupees(s.balance), style = txt(if (rupees(s.balance).length > 8) 17 else 21, Cream))
                    Spacer(GlanceModifier.height(6.dp))
                    Text("−" + rupeesAbs(s.today) + " today", style = txt(12, Expense))
                    Text("Cash " + rupeesAbs(s.cash), style = txt(12, Muted))
                }
            }
        }
    }
}
class BalanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = BalanceWidget() }

// ---------- 2x2 Add ----------
class AddWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Frame(GlanceModifier.fillMaxSize().clickable(actionStartActivity(addIntent(context, "exp"))), bg = Accent) {
                Column(GlanceModifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
                    Text("+", style = txt(48, Ink))
                    Text("Add", style = txt(15, Ink))
                }
            }
        }
    }
}
class AddReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AddWidget() }

// ---------- 4x2 Dashboard ----------
class DashboardWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val s = Repo.snapshot(context)
        val frac = if (s.budget > 0) min(1f, s.month.toFloat() / s.budget) else 0f
        val pct = (frac * 100).toInt()
        provideContent {
            Frame(GlanceModifier.fillMaxSize().clickable(actionStartActivity(openIntent(context)))) {
                Column(GlanceModifier.fillMaxSize()) {
                    Row(GlanceModifier.fillMaxWidth()) {
                        Text("Balance", style = txt(12, Muted))
                        Spacer(GlanceModifier.defaultWeight())
                        Text(SimpleDateFormat("MMM", Locale.ENGLISH).format(Date()) + ", $pct% of budget", style = txt(12, Muted))
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Text(rupees(s.balance), style = txt(28, Cream))
                        Spacer(GlanceModifier.defaultWeight())
                        Text("Cash " + rupeesAbs(s.cash), style = txt(13, Muted))
                    }
                    Spacer(GlanceModifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = frac,
                        modifier = GlanceModifier.fillMaxWidth().height(8.dp),
                        color = ColorProvider(if (frac > 0.85f) Expense else Accent),
                        backgroundColor = ColorProvider(Color(0xFF3A3A3F)),
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Row(GlanceModifier.fillMaxWidth()) {
                        Pill("Expense", Accent, Ink, GlanceModifier.defaultWeight(), addIntent(context, "exp"))
                        Spacer(GlanceModifier.width(8.dp))
                        Pill("Income", Cream, Ink, GlanceModifier.defaultWeight(), addIntent(context, "inc"))
                    }
                }
            }
        }
    }
}
class DashboardReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = DashboardWidget() }

// ---------- 4x1 Quick add ----------
class QuickWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Frame(GlanceModifier.fillMaxSize()) {
                Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Pill("Food", CardBg, Cream, GlanceModifier.defaultWeight(), addIntent(context, "exp", "Food"))
                    Spacer(GlanceModifier.width(6.dp))
                    Pill("Travel", CardBg, Cream, GlanceModifier.defaultWeight(), addIntent(context, "exp", "Travel"))
                    Spacer(GlanceModifier.width(6.dp))
                    Pill("Shop", CardBg, Cream, GlanceModifier.defaultWeight(), addIntent(context, "exp", "Shop"))
                    Spacer(GlanceModifier.width(6.dp))
                    Pill("+", Accent, Ink, GlanceModifier.width(46.dp), addIntent(context, "exp"))
                }
            }
        }
    }
}
class QuickReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = QuickWidget() }
