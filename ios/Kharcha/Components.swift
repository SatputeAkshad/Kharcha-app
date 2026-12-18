import SwiftUI
import UIKit

// MARK: - Look

extension View {
    /// Cream border plus an optional hard offset shadow. Leave room on the parent for the shadow.
    func nb(_ bg: Color, shadow: Color? = nil, off: CGFloat = 6, border: CGFloat = 3) -> some View {
        self.background(bg)
            .overlay(Rectangle().strokeBorder(KColor.cream, lineWidth: border))
            .background(alignment: .topLeading) {
                if let shadow {
                    Rectangle().fill(shadow).offset(x: off, y: off)
                }
            }
    }
}

// MARK: - Controls

/// Big yellow button with a hard cream shadow that presses in.
struct NbButton: View {
    var title: String
    var enabled = true
    var action: () -> Void

    init(_ title: String, enabled: Bool = true, action: @escaping () -> Void) {
        self.title = title; self.enabled = enabled; self.action = action
    }

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(KFont.mono(17, bold: true)).foregroundStyle(KColor.ink)
                .frame(maxWidth: .infinity).frame(height: 58)
        }
        .buttonStyle(NbPressStyle(enabled: enabled))
        .disabled(!enabled)
    }
}

private struct NbPressStyle: ButtonStyle {
    var enabled: Bool
    func makeBody(configuration: Configuration) -> some View {
        let down = configuration.isPressed
        return configuration.label
            .nb(KColor.accent, shadow: down ? nil : KColor.cream, off: 5)
            .offset(x: down ? 5 : 0, y: down ? 5 : 0)
            .opacity(enabled ? 1 : 0.4)
            .padding(.trailing, 5).padding(.bottom, 5)
    }
}

/// Keypad key: flips to the accent colour while pressed so each tap is felt.
struct NbKey: View {
    var label: String
    var action: () -> Void

    var body: some View {
        Button {
            UIImpactFeedbackGenerator(style: .light).impactOccurred()
            action()
        } label: {
            Text(label).font(KFont.mono(label == "Del" ? 16 : 22, bold: true))
                .frame(maxWidth: .infinity).frame(height: 56)
        }
        .buttonStyle(NbKeyStyle())
        .accessibilityLabel(label == "Del" ? "Delete last digit" : label)
    }
}

private struct NbKeyStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(configuration.isPressed ? KColor.ink : KColor.cream)
            .nb(configuration.isPressed ? KColor.accent : KColor.card, border: 2)
    }
}

/// A text link: accent colour, bold, underlined, 48pt tall to tap.
struct LinkText: View {
    var text: String
    var size: CGFloat = KType.body
    var action: () -> Void

    init(_ text: String, size: CGFloat = KType.body, action: @escaping () -> Void) {
        self.text = text; self.size = size; self.action = action
    }

    var body: some View {
        Button(action: action) {
            Mono(text, size, color: KColor.accent, bold: true, underline: true)
                .frame(minHeight: 48).padding(.horizontal, 4)
        }
        .buttonStyle(.plain)
    }
}

/// A drawn cross (Space Mono has no such glyph).
struct CrossIcon: View {
    var color: Color
    var body: some View {
        Path { p in
            p.move(to: .zero); p.addLine(to: CGPoint(x: 14, y: 14))
            p.move(to: CGPoint(x: 14, y: 0)); p.addLine(to: CGPoint(x: 0, y: 14))
        }
        .stroke(color, style: StrokeStyle(lineWidth: 2, lineCap: .square))
        .frame(width: 14, height: 14)
    }
}

/// A category / option chip. A long press (when `onLong` is given) is used to remove custom categories.
struct Chip: View {
    var label: String
    var on: Bool
    var onTap: () -> Void
    var onLong: (() -> Void)? = nil

    var body: some View {
        Mono(label, KType.chip, color: on ? KColor.ink : KColor.cream, bold: true)
            .lineLimit(1).minimumScaleFactor(0.8)
            .frame(maxWidth: .infinity).frame(height: 48)
            .nb(on ? KColor.cream : KColor.card, border: 2)
            .contentShape(Rectangle())
            .onTapGesture(perform: onTap)
            .onLongPressGesture { onLong?() }
            .accessibilityAddTraits(.isButton)
    }
}

/// The yellow-bordered text box used for names and notes.
struct NbField: View {
    var hint: String
    @Binding var text: String
    var caps: TextInputAutocapitalization = .sentences

    var body: some View {
        TextField("", text: $text, prompt: Text(hint).foregroundColor(KColor.muted))
            .font(KFont.mono(16, bold: true))
            .foregroundStyle(KColor.cream)
            .tint(KColor.accent)
            .textInputAutocapitalization(caps)
            .padding(.horizontal, 14).frame(height: 54)
            .nb(KColor.card, border: 2)
    }
}

struct Divider2: View {
    var body: some View { Rectangle().fill(KColor.line).frame(height: 2) }
}

// MARK: - Dates

enum Dates {
    private static func fmt(_ f: String) -> DateFormatter {
        let d = DateFormatter()
        d.locale = Locale(identifier: "en_IN")
        d.dateFormat = f
        return d
    }
    static let short = fmt("d MMM")
    static let time = fmt("h:mm a")
    static let monthYear = fmt("MMM yyyy")
    static let file = fmt("yyyy-MM-dd")

    static func dayLabel(_ d: Date) -> String {
        let cal = Calendar.current
        if cal.isDateInToday(d) { return "Today" }
        if cal.isDateInYesterday(d) { return "Yesterday" }
        return short.string(from: d)
    }

    static func timeOf(_ d: Date) -> String { time.string(from: d).lowercased() }
}

// MARK: - A row in a list of entries

struct TxnRow: View {
    var t: Txn
    var sub: String
    var onDelete: (() -> Void)? = nil

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 4) {
                VStack(alignment: .leading, spacing: 2) {
                    Mono(t.note.isEmpty ? t.category : t.category + ", " + t.note, KType.body, bold: true)
                    Mono(sub, KType.small, color: KColor.muted)
                }
                Spacer(minLength: 8)
                Mono((t.paise < 0 ? "−" : "+") + Money.rupeesAbs(t.paise), KType.body,
                     color: t.paise < 0 ? KColor.expense : KColor.income, bold: true)
                if let onDelete {
                    Button(action: onDelete) {
                        CrossIcon(color: KColor.muted).frame(width: 48, height: 48)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("Delete this entry")
                }
            }
            .frame(minHeight: 64)
            Divider2()
        }
    }
}
