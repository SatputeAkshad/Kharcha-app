import SwiftUI

struct HistoryView: View {
    @EnvironmentObject var store: Store
    @State private var pending: Txn?

    /// Entries come newest first; group them by calendar day and show what was spent each day.
    private var groups: [(label: String, rows: [Txn])] {
        var out: [(label: String, rows: [Txn])] = []
        for t in store.txns {
            let label = Dates.dayLabel(t.ts)
            if let i = out.firstIndex(where: { $0.label == label }) {
                out[i].rows.append(t)
            } else {
                out.append((label: label, rows: [t]))
            }
        }
        return out
    }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                Heading("History", KType.title).padding(.bottom, 8)
                if store.txns.isEmpty {
                    Mono("No entries yet.", KType.body, color: KColor.muted)
                }
                ForEach(groups, id: \.label) { group in
                    let spent = group.rows
                        .filter { $0.paise < 0 && !Cats.nonSpend.contains($0.category) }
                        .reduce(Int64(0)) { $0 - $1.paise }
                    HStack {
                        Mono(group.label, KType.small, color: KColor.muted, bold: true)
                        Spacer()
                        if spent > 0 { Mono("Spent " + Money.rupeesAbs(spent), KType.small, color: KColor.muted) }
                    }
                    .padding(.top, 16).padding(.bottom, 4)
                    ForEach(group.rows) { t in
                        TxnRow(t: t, sub: Dates.timeOf(t.ts)) { pending = t }
                    }
                }
            }
            .padding(.horizontal, 20).padding(.top, 20).padding(.bottom, 24)
        }
        .alert("Delete this entry?", isPresented: Binding(get: { pending != nil }, set: { if !$0 { pending = nil } })) {
            Button("Delete", role: .destructive) { if let t = pending { store.remove(t) }; pending = nil }
            Button("Cancel", role: .cancel) { pending = nil }
        } message: {
            if let t = pending { Text(t.category + "  " + Money.rupees(t.paise)) }
        }
    }
}
