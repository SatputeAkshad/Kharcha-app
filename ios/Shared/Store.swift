import Foundation
import WidgetKit

/// The app's data. It lives in one small JSON file in a folder shared by the app and its widgets,
/// so a widget always shows the same numbers as the app.
final class Store: ObservableObject {
    static let groupId = "group.com.kharcha.app"
    static let shared = Store()

    @Published private(set) var txns: [Txn] = []
    @Published private(set) var loans: [Loan] = []
    @Published private(set) var budget: Int64 = 2_500_000
    @Published private(set) var customExp: [String] = []
    @Published private(set) var customInc: [String] = []
    private var nextId = 1

    /// Shared folder when the app group is available, otherwise the app's own Documents folder.
    static func fileURL() -> URL {
        let fm = FileManager.default
        if let group = fm.containerURL(forSecurityApplicationGroupIdentifier: groupId) {
            return group.appendingPathComponent("kharcha.json")
        }
        let docs = fm.urls(for: .documentDirectory, in: .userDomainMask)[0]
        return docs.appendingPathComponent("kharcha.json")
    }

    /// Used by widgets, which only read.
    static func readDisk() -> KharchaData {
        guard let data = try? Data(contentsOf: fileURL()),
              let decoded = try? JSONDecoder().decode(KharchaData.self, from: data) else { return KharchaData() }
        return decoded
    }

    init() {
        let d = Store.readDisk()
        txns = d.txns.sorted { $0.ts > $1.ts }
        loans = d.loans
        budget = d.budget
        customExp = d.customExp
        customInc = d.customInc
        nextId = max(d.nextId, (d.txns.map(\.id) + d.loans.map(\.id)).max().map { $0 + 1 } ?? 1)
    }

    var balance: Int64 { txns.reduce(0) { $0 + $1.paise } }
    var snapshot: Snapshot { Snapshot.make(from: data) }

    private var data: KharchaData {
        KharchaData(txns: txns, loans: loans, budget: budget, customExp: customExp, customInc: customInc, nextId: nextId)
    }

    private func save() {
        if let encoded = try? JSONEncoder().encode(data) {
            try? encoded.write(to: Store.fileURL(), options: .atomic)
        }
        WidgetCenter.shared.reloadAllTimelines()
    }

    private func newId() -> Int {
        defer { nextId += 1 }
        return nextId
    }

    // MARK: Entries

    func add(paise: Int64, category: String, note: String = "") {
        let t = Txn(id: newId(), paise: paise, category: category, note: note.trimmingCharacters(in: .whitespaces), ts: Date())
        txns.insert(t, at: 0)
        save()
    }

    func remove(_ t: Txn) {
        txns.removeAll { $0.id == t.id }
        save()
    }

    /// Make the balance equal `target` by recording the difference as an "Adjust" entry.
    func setBalance(_ target: Int64) {
        let diff = target - balance
        guard diff != 0 else { return }
        txns.insert(Txn(id: newId(), paise: diff, category: "Adjust", note: "Balance set", ts: Date()), at: 0)
        save()
    }

    func setBudget(_ paise: Int64) {
        budget = paise
        save()
    }

    // MARK: Money lent to someone

    /// You paid `paise` for `name`. Your balance drops now; it comes back when you mark it received.
    func lend(name: String, paise: Int64, remindAfterDays: Int?) {
        let now = Date()
        let due = remindAfterDays.map { Reminders.dueDate(afterDays: $0) }
        let loan = Loan(id: newId(), name: name, paise: paise, createdTs: now, dueTs: due, settledTs: nil)
        loans.insert(loan, at: 0)
        txns.insert(Txn(id: newId(), paise: -paise, category: "Lent", note: name, ts: now), at: 0)
        save()
        if due != nil { Reminders.schedule(loan) }
    }

    /// The money was paid back: it returns to your balance and the reminders stop.
    func received(_ loan: Loan) {
        guard let i = loans.firstIndex(where: { $0.id == loan.id }), loans[i].settledTs == nil else { return }
        let now = Date()
        loans[i].settledTs = now
        txns.insert(Txn(id: newId(), paise: loan.paise, category: "Repaid", note: loan.name, ts: now), at: 0)
        save()
        Reminders.cancel(loanId: loan.id)
    }

    // MARK: Custom categories ("exp" or "inc")

    func addCategory(type: String, name raw: String) {
        let name = String(raw.trimmingCharacters(in: .whitespaces).prefix(10))
        let builtIn = type == "inc" ? Cats.income : Cats.expense
        let existing = builtIn + (type == "inc" ? customInc : customExp)
        guard !name.isEmpty, !existing.contains(where: { $0.caseInsensitiveCompare(name) == .orderedSame }) else { return }
        if type == "inc" { customInc.append(name) } else { customExp.append(name) }
        save()
    }

    func removeCategory(type: String, name: String) {
        if type == "inc" { customInc.removeAll { $0 == name } } else { customExp.removeAll { $0 == name } }
        save()
    }
}
