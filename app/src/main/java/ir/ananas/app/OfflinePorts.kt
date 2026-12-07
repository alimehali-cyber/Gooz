package ir.ananas.app

/** Optional online/store seams remain deliberately inert in the offline v1 artifact. */
internal interface AdsPort {
    fun isReady(): Boolean
    fun showBetweenLives(onFinished: () -> Unit)
    fun showRewarded(onReward: () -> Unit)
}

internal interface BillingPort {
    fun purchase(sku: String, onResult: (Boolean) -> Unit)
    fun restore(onResult: (Set<String>) -> Unit)
}

internal interface TelemetryPort {
    fun record(name: String, properties: Map<String, Number>)
}

internal object NoAds : AdsPort {
    override fun isReady() = false
    override fun showBetweenLives(onFinished: () -> Unit) = onFinished()
    override fun showRewarded(onReward: () -> Unit) = Unit
}

internal object NoBilling : BillingPort {
    override fun purchase(sku: String, onResult: (Boolean) -> Unit) = onResult(false)
    override fun restore(onResult: (Set<String>) -> Unit) = onResult(emptySet())
}

internal object LocalOnlyTelemetry : TelemetryPort {
    private val allowed = setOf("app_open", "life_created", "year_advanced", "session_end", "life_ended", "content_gap")
    override fun record(name: String, properties: Map<String, Number>) {
        // v1 stores no analytics event outside the app's local save; unknown event names are dropped.
        if (name !in allowed) return
    }
}
