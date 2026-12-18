import Foundation

/// Money is stored as whole paise (Rs 1 = 100 paise); no floating point is ever saved.
enum Money {
    private static let formatter: NumberFormatter = {
        let f = NumberFormatter()
        f.locale = Locale(identifier: "en_IN") // lakh / crore grouping: 1,25,000
        f.numberStyle = .decimal
        f.usesGroupingSeparator = true
        f.minimumFractionDigits = 0
        f.maximumFractionDigits = 2
        return f
    }()

    private static func plain(_ paise: Int64) -> String {
        let value = NSDecimalNumber(decimal: Decimal(paise) / 100)
        return formatter.string(from: value) ?? "0"
    }

    /// 12550 -> "₹125.5"
    static func rupees(_ paise: Int64) -> String { "₹" + plain(paise) }

    /// Same as `rupees` but without a minus sign.
    static func rupeesAbs(_ paise: Int64) -> String { "₹" + plain(paise < 0 ? -paise : paise) }

    /// "125.5" -> 12550. Returns 0 for anything that isn't a number.
    static func parsePaise(_ text: String) -> Int64 {
        var s = text.trimmingCharacters(in: .whitespaces)
        if s.hasSuffix(".") { s.removeLast() }
        if s.isEmpty { return 0 }
        guard let d = Decimal(string: s, locale: Locale(identifier: "en_US")) else { return 0 }
        let paise = NSDecimalNumber(decimal: d * 100).rounding(accordingToBehavior: nil)
        return paise.int64Value
    }

    /// Live keypad text -> grouped display, keeping a trailing dot and typed decimals.
    static func groupedInput(_ raw: String) -> String {
        let v = raw.isEmpty ? "0" : raw
        let parts = v.split(separator: ".", maxSplits: 1, omittingEmptySubsequences: false)
        let intPart = Int64(parts.first ?? "0") ?? 0
        let grouped = formatter.string(from: NSNumber(value: intPart)) ?? "0"
        if parts.count == 2 { return grouped + "." + parts[1] }
        return grouped
    }
}
