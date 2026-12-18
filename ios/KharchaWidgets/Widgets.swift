import SwiftUI
import WidgetKit

// MARK: - Data

struct KEntry: TimelineEntry {
    let date: Date
    let snap: Snapshot
}

struct KProvider: TimelineProvider {
    private static let sample = Snapshot(balance: 4_320_100, today: 64_000, month: 1_679_900, budget: 2_500_000, owed: 0, owedCount: 0)

    func placeholder(in context: Context) -> KEntry { KEntry(date: Date(), snap: Self.sample) }

    func getSnapshot(in context: Context, completion: @escaping (KEntry) -> Void) {
        completion(context.isPreview ? KEntry(date: Date(), snap: Self.sample) : current())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<KEntry>) -> Void) {
        // The app reloads widgets after every change; this is a fallback so "today" rolls over at midnight.
        completion(Timeline(entries: [current()], policy: .after(Date().addingTimeInterval(1800))))
    }

    private func current() -> KEntry { KEntry(date: Date(), snap: Snapshot.make(from: Store.readDisk())) }
}

private func url(_ s: String) -> URL { URL(string: s)! }

/// Cream border around the widget's own rounded shape.
private struct Frame: ViewModifier {
    var fill: Color
    func body(content: Content) -> some View {
        content.containerBackground(for: .widget) {
            ZStack {
                fill
                ContainerRelativeShape().strokeBorder(KColor.cream, lineWidth: 3)
            }
        }
    }
}

private extension View {
    func kframe(fill: Color = KColor.card) -> some View { modifier(Frame(fill: fill)) }
}

/// A small bordered button inside a widget (medium sizes can hold several links).
private func pill(_ label: String, to link: String, fill: Color, text: Color) -> some View {
    Link(destination: url(link)) {
        Mono(label, KType.small, color: text, bold: true)
            .frame(maxWidth: .infinity).frame(height: 40)
            .background(fill)
            .overlay(RoundedRectangle(cornerRadius: 10).strokeBorder(KColor.cream, lineWidth: 2))
            .clipShape(RoundedRectangle(cornerRadius: 10))
    }
}

// MARK: - Balance (small)

struct BalanceView: View {
    let entry: KEntry
    var body: some View {
        let s = entry.snap
        VStack(alignment: .leading, spacing: 0) {
            Mono("Balance", KType.chip, color: KColor.muted)
            Spacer()
            Text(Money.rupees(s.balance))
                .font(KFont.heading(22)).foregroundStyle(KColor.cream)
                .lineLimit(1).minimumScaleFactor(0.5)
            Mono("−" + Money.rupeesAbs(s.today) + " today", KType.chip, color: KColor.expense, bold: true)
                .padding(.top, 6)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .widgetURL(url("kharcha://open"))
        .kframe()
    }
}

struct BalanceWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "KharchaBalance", provider: KProvider()) { BalanceView(entry: $0) }
            .configurationDisplayName("Balance")
            .description("Your balance and today's spend.")
            .supportedFamilies([.systemSmall])
    }
}

// MARK: - Add (small)

struct AddTileView: View {
    let entry: KEntry
    var body: some View {
        VStack(spacing: 2) {
            Heading("+", 56, color: KColor.ink)
            Mono("Add", 15, color: KColor.ink, bold: true)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .widgetURL(url("kharcha://add?type=exp"))
        .kframe(fill: KColor.accent)
    }
}

struct AddWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "KharchaAdd", provider: KProvider()) { AddTileView(entry: $0) }
            .configurationDisplayName("Add")
            .description("One tap to add an expense with the number pad ready.")
            .supportedFamilies([.systemSmall])
    }
}

// MARK: - Dashboard (medium)

struct DashboardView: View {
    let entry: KEntry
    var body: some View {
        let s = entry.snap
        let frac = s.budget > 0 ? min(1.0, Double(s.month) / Double(s.budget)) : 0
        let monthName = Date().formatted(.dateTime.month(.abbreviated))
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Mono("Balance", KType.chip, color: KColor.muted)
                Spacer()
                Mono(monthName + ", \(Int(frac * 100))% of budget", KType.chip, color: KColor.muted)
            }
            Text(Money.rupees(s.balance))
                .font(KFont.heading(30)).foregroundStyle(KColor.cream)
                .lineLimit(1).minimumScaleFactor(0.5)
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Rectangle().fill(Color(hex: 0x3A3A3F))
                    Rectangle().fill(frac > 0.85 ? KColor.expense : KColor.accent).frame(width: geo.size.width * frac)
                }
            }
            .frame(height: 8)
            Spacer(minLength: 2)
            HStack(spacing: 10) {
                pill("Expense", to: "kharcha://add?type=exp", fill: KColor.accent, text: KColor.ink)
                pill("Income", to: "kharcha://add?type=inc", fill: KColor.cream, text: KColor.ink)
            }
        }
        .kframe()
    }
}

struct DashboardWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "KharchaDashboard", provider: KProvider()) { DashboardView(entry: $0) }
            .configurationDisplayName("Dashboard")
            .description("Balance, budget, and quick Expense / Income buttons.")
            .supportedFamilies([.systemMedium])
    }
}

// MARK: - Quick add (medium)

struct QuickView: View {
    let entry: KEntry
    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Mono("Quick add", KType.chip, color: KColor.muted)
            HStack(spacing: 8) {
                pill("Food", to: "kharcha://add?type=exp&cat=Food", fill: KColor.card, text: KColor.cream)
                pill("Travel", to: "kharcha://add?type=exp&cat=Travel", fill: KColor.card, text: KColor.cream)
                pill("Shop", to: "kharcha://add?type=exp&cat=Shop", fill: KColor.card, text: KColor.cream)
                pill("+", to: "kharcha://add?type=exp", fill: KColor.accent, text: KColor.ink).frame(width: 52)
            }
        }
        .kframe()
    }
}

struct QuickWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "KharchaQuick", provider: KProvider()) { QuickView(entry: $0) }
            .configurationDisplayName("Quick add")
            .description("Add to your usual categories in one tap.")
            .supportedFamilies([.systemMedium])
    }
}

// MARK: - Bundle

@main
struct KharchaWidgets: WidgetBundle {
    var body: some Widget {
        BalanceWidget()
        AddWidget()
        DashboardWidget()
        QuickWidget()
    }
}
