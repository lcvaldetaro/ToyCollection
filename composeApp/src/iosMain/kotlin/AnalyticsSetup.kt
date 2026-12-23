import club.gepetto.gcadslib.IosAnalytics
import club.gepetto.gcadslib.IosAnalyticsBridge

/** Implemented in Swift (iosApp/iosApp/AnalyticsBridge.swift), which has the Firebase SDK. */
interface AppAnalyticsBridge {
    fun logEvent(name: String, params: Map<String, Any>)
}

/** Called from Swift before MainViewController(), so that no event is lost. */
fun registerAnalyticsBridge(bridge: AppAnalyticsBridge) {
    IosAnalytics.bridge = object : IosAnalyticsBridge {
        override fun logEvent(name: String, params: Map<String, Any>) = bridge.logEvent(name, params)
    }
}
