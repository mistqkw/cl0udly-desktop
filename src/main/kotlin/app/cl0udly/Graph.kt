package app.cl0udly

import app.cl0udly.api.EventHub
import app.cl0udly.api.OpenCodeApi
import app.cl0udly.data.Hub
import app.cl0udly.data.Prefs
import app.cl0udly.runtime.RuntimeController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.swing.Swing

/** The app's singletons, created once at start (like Graph on the phone). */
object Graph {
    // one failed background job shows as a toast instead of an error dumped on the console mid-way
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Swing + kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        System.err.println("cl0udly: background job failed: $e"); e.printStackTrace() // i18n-ignore
        runCatching { hub.toasts.tryEmit(e.message?.take(200) ?: "Something went wrong") }
    })
    val prefs = Prefs()
    val api = OpenCodeApi(prefs)
    val runtime = RuntimeController(prefs, scope)
    /** Address of another computer's server, or empty for our own: EventHub reconnects when it changes. */
    val remote = MutableStateFlow(prefs.remoteUrl)
    val events = EventHub(api, runtime)
    val hub: Hub = Hub(api, events, prefs, scope)
    val usage = app.cl0udly.data.UsageTracker(api, prefs, events)
    val ocUpdater = app.cl0udly.runtime.OcUpdater(prefs, runtime, scope)

    fun start() {
        app.cl0udly.data.Scheduler.start()
        app.cl0udly.data.ToolCallFix.start()
        runCatching { app.cl0udly.data.LangMaker.load() }
        scope.launch {
            while (true) {
                kotlinx.coroutines.delay(3000)
                runCatching { app.cl0udly.data.LangMaker.pull() }
            }
        }
        if (prefs.remoteUrl.isBlank()) runtime.start()
        events.start(scope)
        hub.start()
        usage.start()
        ocUpdater.start()
        // the phone syncs its chats and memory with this computer while Remote Control is on
        scope.launch { androidx.compose.runtime.snapshotFlow { prefs.remoteControl }.collect { app.cl0udly.data.SyncServer.follow(it) } }
    }

    fun useRemote(url: String, password: String) {
        prefs.remoteUrl = url.trim().trimEnd('/'); prefs.remotePassword = password
        remote.value = prefs.remoteUrl
        if (prefs.remoteUrl.isBlank()) runtime.start() else runtime.stop()
    }
}
