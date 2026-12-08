package app.cl0udly.data

import app.cl0udly.Graph
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.Calendar

/** Scheduled task, as on the phone: at the given time it starts a chat in the folder and sends the prompt. */
@Serializable
data class ScheduledTask(
    val id: String,
    val title: String,
    val prompt: String,
    val directory: String,
    val hour: Int,
    val minute: Int,
    val repeat: String,          // once | daily | weekly
    val enabled: Boolean = true,
    val lastRun: Long = 0,
    /** When it is due next; set when saved and after each run. */
    val nextAt: Long = 0,
)

/**
 * The phone wakes itself with an alarm; here a check every half minute runs what is due while cl0udly is
 * open (in the tray too). A task missed while the computer was off runs once when the app starts.
 */
object Scheduler {
    private val json = Json { ignoreUnknownKeys = true }
    val tasks = androidx.compose.runtime.mutableStateListOf<ScheduledTask>()
    private var started = false

    fun start() {
        if (started) return
        started = true
        tasks.clear(); tasks.addAll(runCatching { json.decodeFromString(ListSerializer(ScheduledTask.serializer()), Graph.prefs.scheduledJson) }.getOrDefault(emptyList()))
        Graph.scope.launch {
            while (true) {
                val now = System.currentTimeMillis()
                tasks.filter { it.enabled && it.nextAt in 1..now }.forEach { run(it) }
                delay(30_000)
            }
        }
    }

    private fun save() { Graph.prefs.scheduledJson = json.encodeToString(ListSerializer(ScheduledTask.serializer()), tasks.toList()) }

    fun upsert(t: ScheduledTask) {
        val i = tasks.indexOfFirst { it.id == t.id }
        val fixed = t.copy(nextAt = if (t.enabled) nextTime(t) else 0)
        if (i >= 0) tasks[i] = fixed else tasks.add(fixed)
        save()
    }

    fun remove(id: String) { tasks.removeAll { it.id == id }; save() }

    fun nextTime(t: ScheduledTask, from: Long = System.currentTimeMillis()): Long {
        val c = Calendar.getInstance().apply { timeInMillis = from; set(Calendar.HOUR_OF_DAY, t.hour); set(Calendar.MINUTE, t.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (c.timeInMillis <= from) c.add(Calendar.DAY_OF_YEAR, if (t.repeat == "weekly") 7 else 1)
        return c.timeInMillis
    }

    private suspend fun run(t: ScheduledTask) {
        // marked first, so a slow start can't run it twice
        val i = tasks.indexOfFirst { it.id == t.id }
        if (i < 0) return
        val again = t.repeat != "once"
        tasks[i] = t.copy(lastRun = System.currentTimeMillis(), enabled = again, nextAt = if (again) nextTime(t) else 0)
        save()
        runCatching { Graph.hub.startAndSend(t.directory.ifBlank { Paths.chats.absolutePath }, t.prompt) }
            .onFailure { Graph.hub.toasts.tryEmit("Scheduled task failed: ${it.message}") }
        Desktop.notify("cl0udly", app.cl0udly.data.I18n.t("Started: ${t.title}"))
    }
}
