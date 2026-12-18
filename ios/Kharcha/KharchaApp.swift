import SwiftUI
import UserNotifications

enum Tab: String { case home, history, owed, report }

/// What a widget or notification asked the app to open.
struct AddRequest: Identifiable {
    let id = UUID()
    var mode: String   // "exp", "inc" or "lent"
    var cat: String?
}

final class Router: ObservableObject {
    static let shared = Router()
    @Published var tab: Tab = .home
    @Published var add: AddRequest?

    /// kharcha://add?type=exp&cat=Food   kharcha://owed   kharcha://open
    func handle(_ url: URL) {
        guard url.scheme == "kharcha" else { return }
        switch url.host {
        case "add":
            let items = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems ?? []
            let type = items.first { $0.name == "type" }?.value ?? "exp"
            let cat = items.first { $0.name == "cat" }?.value
            add = AddRequest(mode: type == "inc" ? "inc" : "exp", cat: cat)
        case "owed":
            add = nil
            tab = .owed
        default:
            add = nil
            tab = .home
        }
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(_ application: UIApplication,
                     didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    // Show reminders even while the app is open.
    func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification,
                                withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void) {
        completionHandler([.banner, .sound])
    }

    // Tapping a reminder opens the Owed tab.
    func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                withCompletionHandler completionHandler: @escaping () -> Void) {
        if response.notification.request.content.userInfo["screen"] as? String == "owed" {
            DispatchQueue.main.async { Router.shared.handle(URL(string: "kharcha://owed")!) }
        }
        completionHandler()
    }
}

@main
struct KharchaApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var delegate
    @StateObject private var store = Store.shared
    @StateObject private var router = Router.shared

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .environmentObject(router)
                .preferredColorScheme(.dark)
                .onOpenURL { router.handle($0) }
        }
    }
}

struct RootView: View {
    @EnvironmentObject var router: Router

    var body: some View {
        VStack(spacing: 0) {
            Group {
                switch router.tab {
                case .home: HomeView()
                case .history: HistoryView()
                case .owed: OwedView()
                case .report: ReportView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            NavBar()
        }
        .background(KColor.ink.ignoresSafeArea())
        .fullScreenCover(item: $router.add) { request in
            AddView(request: request)
        }
    }
}

private struct NavBar: View {
    @EnvironmentObject var router: Router
    private let tabs: [(Tab, String)] = [(.home, "Home"), (.history, "History"), (.owed, "Owed"), (.report, "Report")]

    var body: some View {
        HStack(spacing: 0) {
            ForEach(tabs, id: \.0) { tab, label in
                let on = router.tab == tab
                Button { router.tab = tab } label: {
                    Mono(label, KType.small, color: on ? KColor.cream : KColor.muted, bold: true)
                        .frame(maxWidth: .infinity).frame(height: 64)
                        .overlay(alignment: .top) {
                            Rectangle().fill(on ? KColor.accent : KColor.ink).frame(height: 5)
                        }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
            }
        }
        .overlay(Rectangle().strokeBorder(KColor.cream, lineWidth: 3))
        .background(KColor.ink)
    }
}
