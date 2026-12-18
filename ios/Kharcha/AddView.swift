import SwiftUI

struct AddView: View {
    let request: AddRequest

    @EnvironmentObject var store: Store
    @Environment(\.dismiss) private var dismiss
    @FocusState private var focused: Bool

    @State private var mode = "exp"
    @State private var cat = "Food"
    @State private var amt = ""
    @State private var note = ""
    @State private var who = ""
    @State private var days: Int? = 3
    @State private var showNew = false
    @State private var newName = ""
    @State private var removing: String?
    @State private var ready = false

    private var typeKey: String { mode == "inc" ? "inc" : "exp" }
    private var cats: [String] {
        mode == "inc" ? Cats.income + store.customInc : Cats.expense + store.customExp
    }
    private var builtInCount: Int { mode == "inc" ? Cats.income.count : Cats.expense.count }
    private var paise: Int64 { Money.parsePaise(amt) }
    private var canSave: Bool { paise > 0 && (mode != "lent" || !who.trimmingCharacters(in: .whitespaces).isEmpty) }
    private var names: [String] {
        var seen: [String] = []
        for l in store.loans where !seen.contains(l.name) { seen.append(l.name) }
        return Array(seen.prefix(6))
    }

    var body: some View {
        GeometryReader { geo in
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    topBar
                    Spacer(minLength: 24)
                    amountBlock
                    if mode == "lent" { lentBlock } else { categoryBlock }
                    keypad
                    NbButton(saveLabel, enabled: canSave, action: save)
                }
                .padding(.horizontal, 20).padding(.top, 8).padding(.bottom, 20)
                .frame(minHeight: geo.size.height)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(KColor.ink.ignoresSafeArea())
        .onAppear {
            guard !ready else { return }
            ready = true
            mode = request.mode
            cat = request.cat ?? (request.mode == "inc" ? "Salary" : "Food")
        }
        .alert("New category", isPresented: $showNew) {
            TextField("e.g. Pets (up to 10 letters)", text: $newName)
            Button("Add") {
                let n = String(newName.trimmingCharacters(in: .whitespaces).prefix(10))
                if !n.isEmpty { store.addCategory(type: typeKey, name: n); cat = n }
            }
            Button("Cancel", role: .cancel) {}
        }
        .alert("Remove \"\(removing ?? "")\"?", isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } })) {
            Button("Remove", role: .destructive) {
                if let r = removing {
                    store.removeCategory(type: typeKey, name: r)
                    if cat == r { cat = "Other" }
                }
                removing = nil
            }
            Button("Keep", role: .cancel) { removing = nil }
        } message: {
            Text("Entries already saved under it keep the name.")
        }
    }

    // MARK: Pieces

    private var topBar: some View {
        HStack {
            LinkText("Back") { dismiss() }
            Spacer()
            HStack(spacing: 0) {
                ForEach([("exp", "Expense"), ("inc", "Income"), ("lent", "Lent")], id: \.0) { m, label in
                    let on = mode == m
                    Button {
                        mode = m
                        if m == "exp" { cat = "Food" }
                        if m == "inc" { cat = "Salary" }
                    } label: {
                        Mono(label, KType.chip, color: on ? KColor.ink : KColor.cream, bold: true)
                            .padding(.horizontal, 11).frame(height: 44)
                            .background(on ? KColor.cream : KColor.ink)
                    }
                    .buttonStyle(.plain)
                }
            }
            .overlay(Rectangle().strokeBorder(KColor.cream, lineWidth: 3))
        }
    }

    private var amountBlock: some View {
        let shown = Money.groupedInput(amt)
        return VStack(alignment: .leading, spacing: 6) {
            Mono(mode == "lent" ? "You paid for someone" : "Amount", KType.small, color: KColor.muted, bold: true)
            Heading("₹" + shown, shown.count <= 6 ? 52 : (shown.count <= 8 ? 42 : 32),
                    color: amt.isEmpty ? KColor.muted : KColor.cream)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    private var categoryBlock: some View {
        let all = cats + ["+ New"]
        let rows = stride(from: 0, to: all.count, by: 4).map { Array(all[$0..<min($0 + 4, all.count)]) }
        return VStack(alignment: .leading, spacing: 8) {
            Mono("Category", KType.small, color: KColor.muted, bold: true)
            ForEach(rows.indices, id: \.self) { r in
                HStack(spacing: 8) {
                    ForEach(rows[r], id: \.self) { c in
                        let isNew = c == "+ New"
                        let isCustom = !isNew && (cats.firstIndex(of: c) ?? 0) >= builtInCount
                        Chip(label: c, on: !isNew && c == cat,
                             onTap: { if isNew { newName = ""; showNew = true } else { cat = c } },
                             onLong: isCustom ? { removing = c } : nil)
                    }
                    if rows[r].count < 4 {
                        ForEach(0..<(4 - rows[r].count), id: \.self) { _ in Color.clear.frame(maxWidth: .infinity, maxHeight: 1) }
                    }
                }
            }
            NbField(hint: "Note (optional)", text: Binding(get: { note }, set: { note = String($0.prefix(40)) }))
                .focused($focused)
        }
    }

    private var lentBlock: some View {
        VStack(alignment: .leading, spacing: 8) {
            Mono("Who owes you", KType.small, color: KColor.muted, bold: true)
            NbField(hint: "Name, e.g. Rahul", text: Binding(get: { who }, set: { who = String($0.prefix(24)) }), caps: .words)
                .focused($focused)
            if !names.isEmpty {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(names, id: \.self) { n in
                            Chip(label: n, on: who == n, onTap: { who = n }).frame(width: 96)
                        }
                    }
                }
            }
            Mono("Remind me", KType.small, color: KColor.muted, bold: true).padding(.top, 4)
            HStack(spacing: 8) {
                ForEach([("Tomorrow", 1), ("In 3 days", 3), ("In 1 week", 7), ("Never", 0)], id: \.0) { label, d in
                    let value: Int? = d == 0 ? nil : d
                    Chip(label: label, on: days == value, onTap: { days = value })
                }
            }
        }
    }

    private var keypad: some View {
        VStack(spacing: 8) {
            ForEach([["1", "2", "3"], ["4", "5", "6"], ["7", "8", "9"], [".", "0", "Del"]], id: \.self) { row in
                HStack(spacing: 8) {
                    ForEach(row, id: \.self) { k in NbKey(label: k) { press(k) } }
                }
            }
        }
    }

    private var saveLabel: String {
        if paise <= 0 { return mode == "inc" ? "Save income" : (mode == "lent" ? "Lend" : "Save expense") }
        if mode == "lent" { return "Lend " + Money.rupees(paise) }
        return mode == "inc" ? "Save +" + Money.rupees(paise) : "Save −" + Money.rupees(paise)
    }

    // MARK: Actions

    private func press(_ k: String) {
        focused = false
        var a = amt
        switch k {
        case "Del": a = String(a.dropLast())
        case ".": if !a.contains(".") { a = (a.isEmpty ? "0" : a) + "." }
        default: a = a == "0" ? k : a + k
        }
        if let dot = a.firstIndex(of: ".") {
            if a.distance(from: dot, to: a.endIndex) > 3 { return }
        }
        if a.replacingOccurrences(of: ".", with: "").count > 8 { return }
        amt = a
    }

    private func save() {
        guard canSave else { return }
        focused = false
        switch mode {
        case "lent":
            if days != nil { Reminders.requestPermission() }
            store.lend(name: who.trimmingCharacters(in: .whitespaces), paise: paise, remindAfterDays: days)
            dismiss()
            Router.shared.tab = .owed
        case "inc":
            store.add(paise: paise, category: cat, note: note)
            dismiss()
        default:
            store.add(paise: -paise, category: cat, note: note)
            dismiss()
        }
    }
}
