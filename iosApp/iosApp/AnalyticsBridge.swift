import FirebaseAnalytics
import FirebaseCore
import Foundation
import composeApp

/// Sends the events of the shared Kotlin code (gcadslib AnalyticsTracker) to Firebase Analytics.
/// Firebase needs iosApp/iosApp/GoogleService-Info.plist (from the Firebase console): without it nothing is sent.
final class AnalyticsBridge: AppAnalyticsBridge {
    private let configured: Bool

    private init(configured: Bool) {
        self.configured = configured
    }

    static func start() {
        let configured = Foundation.Bundle.main.path(forResource: "GoogleService-Info", ofType: "plist") != nil
        if configured {
            FirebaseApp.configure()
        }
        // Debug builds also register without the plist, to show the events in the console.
        #if !DEBUG
        guard configured else { return }
        #endif
        AnalyticsSetupKt.registerAnalyticsBridge(bridge: AnalyticsBridge(configured: configured))
    }

    func logEvent(name: String, params: [String: Any]) {
        #if DEBUG
        NSLog("Analytics event: %@ %@ (sent to Firebase: %@)", name, params.description, configured ? "yes" : "no")
        #endif
        if configured {
            Analytics.logEvent(name, parameters: params)
        }
    }
}
