import SwiftUI
import UIKit

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}

/// The same palette as the Android app.
enum KColor {
    static let ink = Color(hex: 0x0E0E0F)
    static let card = Color(hex: 0x17171A)
    static let cream = Color(hex: 0xF5F1E8)
    static let muted = Color(hex: 0xB4B0A5)
    static let accent = Color(hex: 0xFFD23F)
    static let expense = Color(hex: 0xFF8A7A)
    static let income = Color(hex: 0x5BE3A0)
    static let line = Color(hex: 0x2A2A2F)
}

/// One type scale for the whole app. Nothing smaller than 12pt.
enum KType {
    static let display: CGFloat = 40   // the balance
    static let title: CGFloat = 26     // screen titles
    static let section: CGFloat = 16   // section headings
    static let body: CGFloat = 15      // rows, labels
    static let small: CGFloat = 13     // captions, helper text
    static let chip: CGFloat = 12      // category chips (4 across)
}

/// Body text in Space Mono.
struct Mono: View {
    var text: String
    var size: CGFloat = KType.body
    var color: Color = KColor.cream
    var bold = false
    var underline = false

    init(_ text: String, _ size: CGFloat = KType.body, color: Color = KColor.cream, bold: Bool = false, underline: Bool = false) {
        self.text = text; self.size = size; self.color = color; self.bold = bold; self.underline = underline
    }

    var body: some View {
        Text(text).font(KFont.mono(size, bold: bold)).foregroundStyle(color).underline(underline)
    }
}

/// Headings and big numbers in Unbounded.
struct Heading: View {
    var text: String
    var size: CGFloat
    var color: Color = KColor.cream

    init(_ text: String, _ size: CGFloat, color: Color = KColor.cream) {
        self.text = text; self.size = size; self.color = color
    }

    var body: some View {
        Text(text).font(KFont.heading(size)).foregroundStyle(color).lineLimit(1).minimumScaleFactor(0.5)
    }
}

enum KFont {
    /// Space Mono for everything you read.
    static func mono(_ size: CGFloat, bold: Bool = false) -> Font {
        .custom(bold ? "SpaceMono-Bold" : "SpaceMono-Regular", size: size, relativeTo: .body)
    }

    /// Unbounded (a variable font) pinned to its heaviest weight. If the font can't be loaded,
    /// iOS quietly uses the system font, so the app still works.
    static func heading(_ size: CGFloat) -> Font {
        let wght = UIFontDescriptor.AttributeName(rawValue: "NSCTFontVariationAttribute")
        let descriptor = UIFontDescriptor(fontAttributes: [.family: "Unbounded"])
            .addingAttributes([wght: [2003265652: 900]]) // 'wght' axis tag
        return Font(UIFont(descriptor: descriptor, size: size))
    }
}
