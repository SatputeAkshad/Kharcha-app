import SwiftUI

struct HomeView: View {
    @EnvironmentObject var store: Store
    @EnvironmentObject var router: Router
    @State private var showBalance = false
    @State private var showBudget = false
    @State private var balanceText = ""
    @State private var budgetText = ""

    var body: some View {
        let snap = store.snapshot
        let frac = snap.budget > 0 ? min(1.0, Double(snap.month) / Double(snap.budget)) : 0
        let balanceString = Money.rupees(store.balance)

        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                header
                card(snap: snap, frac: frac, balanceString: balanceString)
                NbButton("Add expense") { router.add = AddRequest(mode: "exp", cat: nil) }

                HStack {
                    Heading("Recent", KType.section)
                    Spacer()
                    LinkText("See all") { router.tab = .history }
                }
                if store.txns.isEmpty {
                    Mono("Nothing here yet. Tap Add expense to log your first one.", KType.body, color: KColor.muted)
                }
                VStack(spacing: 0) {
                    ForEach(store.txns.prefix(6)) { t in
                        TxnRow(t: t, sub: Dates.dayLabel(t.ts))
                    }
                }
            }
            .padding(.horizontal, 20).padding(.top, 16).padding(.bottom, 24)
        }
        .alert("Set your balance (₹)", isPresented: $showBalance) {
            TextField("0", text: $balanceText).keyboardType(.decimalPad)
            Button("Save") { store.setBalance(Money.parsePaise(balanceText)) }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Type the amount you actually have right now. Kharcha saves the difference as an \"Adjust\" entry, so your history still adds up.")
        }
        .alert("Monthly budget (₹)", isPresented: $showBudget) {
            TextField("25000", text: $budgetText).keyboardType(.numberPad)
            Button("Save") { store.setBudget(Money.parsePaise(budgetText)) }
            Button("Cancel", role: .cancel) {}
        }
    }

    private var header: some View {
        HStack {
            HStack(spacing: 10) {
                Heading("₹", 16, color: KColor.ink)
                    .frame(width: 34, height: 34)
                    .nb(KColor.accent, shadow: KColor.cream, off: 3)
                Heading("Kharcha", 22)
            }
            Spacer()
            Mono(Dates.monthYear.string(from: Date()), KType.small, color: KColor.muted, bold: true)
        }
    }

    private func card(snap: Snapshot, frac: Double, balanceString: String) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Mono("Balance", KType.small, color: KColor.muted, bold: true)
                Spacer()
                LinkText("Set balance", size: KType.small) {
                    balanceText = NSDecimalNumber(decimal: Decimal(store.balance) / 100).stringValue
                    showBalance = true
                }
            }
            Text(balanceString)
                .font(KFont.heading(balanceString.count > 9 ? 30 : KType.display))
                .foregroundStyle(KColor.cream)
                .lineLimit(1).minimumScaleFactor(0.5)
                .contentTransition(.numericText(value: Double(store.balance)))
                .animation(.easeOut(duration: 0.45), value: store.balance)

            HStack {
                Mono("Spent today", KType.body, color: KColor.muted)
                Spacer()
                Mono("−" + Money.rupeesAbs(snap.today), KType.body, color: KColor.expense, bold: true)
            }

            if snap.owed > 0 {
                Button { router.tab = .owed } label: {
                    HStack {
                        Mono("Owed to you", KType.body, color: KColor.accent, bold: true, underline: true)
                        Spacer()
                        Mono(Money.rupeesAbs(snap.owed) + " from \(snap.owedCount) " + (snap.owedCount == 1 ? "person" : "people"),
                             KType.body, color: KColor.accent, bold: true)
                    }
                    .frame(minHeight: 48)
                }
                .buttonStyle(.plain)
            }

            Button {
                budgetText = String(store.budget / 100)
                showBudget = true
            } label: {
                VStack(spacing: 8) {
                    HStack {
                        HStack(spacing: 10) {
                            Mono("Budget", KType.small, color: KColor.muted)
                            Mono("Change", KType.small, color: KColor.accent, bold: true, underline: true)
                        }
                        Spacer()
                        Mono(Money.rupeesAbs(snap.month) + " of " + Money.rupeesAbs(snap.budget), KType.small, color: KColor.muted)
                    }
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Rectangle().strokeBorder(KColor.cream, lineWidth: 2)
                            Rectangle().fill(frac > 0.85 ? KColor.expense : KColor.accent)
                                .frame(width: max(0, geo.size.width * frac))
                        }
                    }
                    .frame(height: 16)
                }
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Change monthly budget")
        }
        .padding(.horizontal, 18).padding(.top, 6).padding(.bottom, 18)
        .nb(KColor.card, shadow: KColor.accent, off: 6)
        .padding(.trailing, 6).padding(.bottom, 6)
    }
}
