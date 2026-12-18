import Foundation

enum Period: String, CaseIterable, Identifiable {
    case week = "Week", month = "Month", year = "Year"
    var id: String { rawValue }
    var unit: Calendar.Component {
        switch self {
        case .week: return .weekOfYear
        case .month: return .month
        case .year: return .year
        }
    }
}

struct Summary: Identifiable {
    var id: Date { from }
    var label: String
    var from: Date
    var to: Date
    var income: Int64
    var spent: Int64
    var net: Int64 { income - spent }
}

enum Report {
    /// Weeks start on Monday.
    private static var calendar: Calendar {
        var c = Calendar(identifier: .gregorian)
        c.firstWeekday = 2
        c.minimumDaysInFirstWeek = 4
        return c
    }

    /// Start of the period `offset` periods ago (0 = the current one).
    static func start(_ p: Period, offset: Int) -> Date {
        let cal = calendar
        let comps: Set<Calendar.Component>
        switch p {
        case .week: comps = [.yearForWeekOfYear, .weekOfYear]
        case .month: comps = [.year, .month]
        case .year: comps = [.year]
        }
        let thisStart = cal.date(from: cal.dateComponents(comps, from: Date())) ?? Date()
        return cal.date(byAdding: p.unit, value: -offset, to: thisStart) ?? thisStart
    }

    private static func label(_ p: Period, _ from: Date, _ to: Date) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_IN")
        switch p {
        case .week:
            f.dateFormat = "d MMM"
            return f.string(from: from) + " – " + f.string(from: to.addingTimeInterval(-1))
        case .month:
            f.dateFormat = "MMM yyyy"
            return f.string(from: from)
        case .year:
            f.dateFormat = "yyyy"
            return f.string(from: from)
        }
    }

    static func summarize(_ txns: [Txn], _ p: Period, offset: Int) -> Summary {
        let from = start(p, offset: offset)
        let to = start(p, offset: offset - 1)
        var income: Int64 = 0
        var spent: Int64 = 0
        for t in txns where t.ts >= from && t.ts < to {
            if t.paise > 0 && !Cats.nonIncome.contains(t.category) { income += t.paise }
            if t.paise < 0 && !Cats.nonSpend.contains(t.category) { spent += -t.paise }
        }
        return Summary(label: label(p, from, to), from: from, to: to, income: income, spent: spent)
    }

    /// Spending per category in the given period, biggest first.
    static func byCategory(_ txns: [Txn], _ p: Period, offset: Int) -> [(name: String, paise: Int64)] {
        let from = start(p, offset: offset)
        let to = start(p, offset: offset - 1)
        var totals: [String: Int64] = [:]
        for t in txns where t.ts >= from && t.ts < to && t.paise < 0 && !Cats.nonSpend.contains(t.category) {
            totals[t.category, default: 0] += -t.paise
        }
        return totals.map { (name: $0.key, paise: $0.value) }.sorted { $0.paise > $1.paise }
    }
}

/// Builds the sheets of the Excel file, the same ones as the Android app.
enum Exporter {
    private static func rs(_ paise: Int64) -> XlsxCell { .number(Decimal(paise) / 100) }

    private static func typeOf(_ t: Txn) -> String {
        switch t.category {
        case "Lent": return "Lent"
        case "Repaid": return "Repaid"
        case "Adjust": return "Adjustment"
        default: return t.paise < 0 ? "Expense" : "Income"
        }
    }

    static func sheets(txns: [Txn], loans: [Loan]) -> [XlsxSheet] {
        func formatter(_ format: String) -> DateFormatter {
            let f = DateFormatter()
            f.locale = Locale(identifier: "en_US_POSIX")
            f.dateFormat = format
            return f
        }
        let day = formatter("yyyy-MM-dd"), time = formatter("HH:mm"), ym = formatter("yyyy-MM"), yr = formatter("yyyy")
        var cal = Calendar(identifier: .gregorian)
        cal.firstWeekday = 2
        cal.minimumDaysInFirstWeek = 4
        let asc = txns.sorted { $0.ts < $1.ts }

        let all = XlsxSheet(
            name: "Transactions",
            header: ["Date", "Time", "Type", "Category", "Note", "Amount (Rs)", "Year", "Month", "Week"],
            rows: asc.map { t in
                [.text(day.string(from: t.ts)), .text(time.string(from: t.ts)), .text(typeOf(t)),
                 .text(t.category), .text(t.note), rs(t.paise),
                 .number(Decimal(cal.component(.yearForWeekOfYear, from: t.ts))),
                 .number(Decimal(cal.component(.month, from: t.ts))),
                 .number(Decimal(cal.component(.weekOfYear, from: t.ts)))]
            }
        )

        func periodSheet(_ name: String, _ first: String, _ p: Period, _ f: DateFormatter) -> XlsxSheet {
            let earliest = asc.first?.ts ?? Date()
            var rows: [[XlsxCell]] = []
            var off = 0
            while off < 600 {
                let s = Report.summarize(txns, p, offset: off)
                rows.append([.text(f.string(from: s.from)), rs(s.income), rs(s.spent), rs(s.net)])
                if s.from <= earliest { break }
                off += 1
            }
            return XlsxSheet(name: name, header: [first, "Income (Rs)", "Spent (Rs)", "Net (Rs)"], rows: Array(rows.reversed()))
        }

        var byMonth: [String: [String: Int64]] = [:]
        for t in asc where t.paise < 0 && !Cats.nonSpend.contains(t.category) {
            byMonth[ym.string(from: t.ts), default: [:]][t.category, default: 0] += -t.paise
        }
        var catRows: [[XlsxCell]] = []
        for month in byMonth.keys.sorted() {
            for (cat, amount) in (byMonth[month] ?? [:]).sorted(by: { $0.value > $1.value }) {
                catRows.append([.text(month), .text(cat), rs(amount)])
            }
        }

        let owed = loans.sorted { $0.createdTs < $1.createdTs }.map { l -> [XlsxCell] in
            [.text(l.name), rs(l.paise), .text(day.string(from: l.createdTs)),
             .text(l.dueTs.map { day.string(from: $0) } ?? ""),
             .text(l.settledTs == nil ? "Owed" : "Received"),
             .text(l.settledTs.map { day.string(from: $0) } ?? "")]
        }

        return [
            all,
            periodSheet("Weekly", "Week starting (Mon)", .week, day),
            periodSheet("Monthly", "Month", .month, ym),
            periodSheet("Yearly", "Year", .year, yr),
            XlsxSheet(name: "By category", header: ["Month", "Category", "Spent (Rs)"], rows: catRows),
            XlsxSheet(name: "Owed", header: ["Person", "Amount (Rs)", "Lent on", "Reminder", "Status", "Received on"], rows: owed),
        ]
    }
}
