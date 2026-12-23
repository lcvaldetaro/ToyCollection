import SwiftUI
import composeApp

@main
struct iOSApp: App {
    init() {
        AnalyticsBridge.start()
        IosSftpServiceKt.registerIosSftpBridge(bridge: IosSftpBridgeImpl())
    }

    var body: some Scene {
        WindowGroup {
            // Compose handles all insets (safe area, keyboard) itself via GcE2eBox & GcAdaptiveScaffold.
            ContentView().ignoresSafeArea(.all)
        }
    }
}

struct ContentView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainKt.MainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
