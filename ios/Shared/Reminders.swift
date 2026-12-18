import Foundation
import UserNotifications

/// "Collect your money" notifications for money you lent.
/// iOS can't repeat a reminder until you act on it, so each loan gets one notification per morning
/// for `days` mornings starting on the reminder day. Marking it received cancels the rest.
enum Reminders {
    private static let days = 14

    static func requestPermission() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { _, _ in }
    }

    /// 9:00 AM, `afterDays` days from today.
    static func dueDate(afterDays: Int) -> Date {
        let cal = Calendar.current
        let day = cal.date(byAdding: .day, value: afterDays, to: Date()) ?? Date()
        return cal.date(bySettingHour: 9, minute: 0, second: 0, of: day) ?? day
    }

    private static func id(_ loanId: Int, _ n: Int) -> String { "loan-\(loanId)-\(n)" }

    static func schedule(_ loan: Loan) {
        guard let due = loan.dueTs else { return }
        let center = UNUserNotificationCenter.current()
        let cal = Calendar.current
        for n in 0..<days {
            guard let fire = cal.date(byAdding: .day, value: n, to: due), fire > Date() else { continue }
            let content = UNMutableNotificationContent()
            content.title = "Collect your money"
            content.body = "\(loan.name) owes you \(Money.rupees(loan.paise))"
            content.sound = .default
            content.userInfo = ["screen": "owed"]
            let parts = cal.dateComponents([.year, .month, .day, .hour, .minute], from: fire)
            let trigger = UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)
            center.add(UNNotificationRequest(identifier: id(loan.id, n), content: content, trigger: trigger))
        }
    }

    static func cancel(loanId: Int) {
        UNUserNotificationCenter.current().removePendingNotificationRequests(
            withIdentifiers: (0..<days).map { id(loanId, $0) }
        )
    }
}
