import Foundation

/// paise < 0 = money out, paise > 0 = money in.
struct Txn: Codable, Identifiable, Hashable {
    var id: Int
    var paise: Int64
    var category: String
    var note: String
    var ts: Date
}

/// Money you paid for someone else and want back. `settledTs == nil` means still owed.
struct Loan: Codable, Identifiable, Hashable {
    var id: Int
    var name: String
    var paise: Int64
    var createdTs: Date
    var dueTs: Date?
    var settledTs: Date?
}

enum Cats {
    static let expense = ["Food", "Travel", "Bills", "Shop", "Health", "Fun", "Rent", "Other"]
    static let income = ["Salary", "Freelance", "Gift", "Other"]
    /// Categories that move your balance but are not your own spending.
    static let nonSpend: Set<String> = ["Adjust", "Lent"]
    /// Positive entries that are not new income (a correction, or a friend paying you back).
    static let nonIncome: Set<String> = ["Adjust", "Repaid"]
}

/// Everything that is saved to disk.
struct KharchaData: Codable {
    var txns: [Txn] = []
    var loans: [Loan] = []
    var budget: Int64 = 2_500_000 // Rs 25,000
    var customExp: [String] = []
    var customInc: [String] = []
    var nextId: Int = 1
}

struct Snapshot {
    var balance: Int64
    var today: Int64
    var month: Int64
    var budget: Int64
    var owed: Int64
    var owedCount: Int

    static func make(from d: KharchaData, now: Date = Date()) -> Snapshot {
        let cal = Calendar.current
        let dayStart = cal.startOfDay(for: now)
        let monthStart = cal.date(from: cal.dateComponents([.year, .month], from: now)) ?? dayStart
        var today: Int64 = 0
        var month: Int64 = 0
        for t in d.txns where t.paise < 0 && !Cats.nonSpend.contains(t.category) {
            if t.ts >= dayStart { today += -t.paise }
            if t.ts >= monthStart { month += -t.paise }
        }
        let open = d.loans.filter { $0.settledTs == nil }
        return Snapshot(
            balance: d.txns.reduce(0) { $0 + $1.paise },
            today: today, month: month, budget: d.budget,
            owed: open.reduce(0) { $0 + $1.paise }, owedCount: open.count
        )
    }
}
