import SwiftUI

struct OwedView: View {
    @EnvironmentObject var store: Store
    @State private var pending: Loan?

    var body: some View {
        let now = Date()
        let open = store.loans.filter { $0.settledTs == nil }.sorted { ($0.dueTs ?? .distantFuture) < ($1.dueTs ?? .distantFuture) }
        let done = store.loans.filter { $0.settledTs != nil }
        let total = open.reduce(Int64(0)) { $0 + $1.paise }

        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Heading("Owed to you", KType.title)

                VStack(alignment: .leading, spacing: 8) {
                    Mono("Total to collect", KType.small, color: KColor.muted, bold: true)
                    Heading(Money.rupees(total), 36)
                    Mono("\(open.count) " + (open.count == 1 ? "person" : "people"), KType.body, color: KColor.muted)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(18)
                .nb(KColor.card, shadow: KColor.accent, off: 6)
                .padding(.trailing, 6).padding(.bottom, 6)

                if open.isEmpty {
                    Mono("Nobody owes you anything. When you pay for someone, choose Lent on the Add screen.", KType.body, color: KColor.muted)
                }
                ForEach(open) { l in
                    let overdue = (l.dueTs ?? .distantFuture) <= now
                    VStack(alignment: .leading, spacing: 12) {
                        HStack {
                            Mono(l.name, 17, bold: true)
                            Spacer()
                            Heading(Money.rupees(l.paise), KType.section)
                        }
                        Mono(
                            "Lent " + Dates.short.string(from: l.createdTs) + {
                                guard let due = l.dueTs else { return ", no reminder" }
                                return (overdue ? ", was due " : ", reminder ") + Dates.short.string(from: due)
                            }(),
                            KType.small, color: overdue ? KColor.expense : KColor.muted
                        )
                        Button { pending = l } label: {
                            Mono("Mark as received", KType.body, color: KColor.ink, bold: true)
                                .frame(maxWidth: .infinity).frame(height: 48)
                                .nb(KColor.accent, border: 2)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(16)
                    .nb(KColor.card, border: 2)
                }

                if !done.isEmpty {
                    Heading("Settled", KType.section).padding(.top, 8)
                    ForEach(done) { l in
                        HStack {
                            VStack(alignment: .leading, spacing: 2) {
                                Mono(l.name, KType.body, color: KColor.muted, bold: true)
                                Mono("Received " + Dates.short.string(from: l.settledTs ?? l.createdTs), KType.small, color: KColor.muted)
                            }
                            Spacer()
                            Mono(Money.rupees(l.paise), KType.body, color: KColor.muted)
                        }
                    }
                }
            }
            .padding(.horizontal, 20).padding(.top, 20).padding(.bottom, 24)
        }
        .alert("Money received?", isPresented: Binding(get: { pending != nil }, set: { if !$0 { pending = nil } })) {
            Button("Yes, received") { if let l = pending { store.received(l) }; pending = nil }
            Button("Not yet", role: .cancel) { pending = nil }
        } message: {
            if let l = pending {
                Text(l.name + " paid you back " + Money.rupees(l.paise) + ". It will be added back to your balance and the reminders will stop.")
            }
        }
    }
}
