import SwiftUI
import UIKit

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        application.isIdleTimerDisabled = true
        return true
    }

    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        return .landscape
    }
}

@main
struct LaserPulseApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate
    @StateObject private var store = GameStore()

    var body: some Scene {
        WindowGroup {
            Group {
                switch store.screen {
                case .home:
                    HomeView(store: store)
                case .soloBattle:
                    SoloBattleView(store: store)
                case .loadout:
                    LoadoutView(store: store)
                case .gunsmith:
                    GunsmithView(store: store)
                case .lanLobby:
                    LanLobbyView(store: store)
                case .settings:
                    SettingsView(store: store)
                }
            }
            .environment(\.layoutDirection, .rightToLeft)
            .preferredColorScheme(.dark)
            .statusBarHidden(true)
        }
    }
}
