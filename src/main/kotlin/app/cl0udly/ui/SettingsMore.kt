package app.cl0udly.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cl0udly.Graph
import app.cl0udly.data.Desktop
import app.cl0udly.data.Helpers
import app.cl0udly.data.Memory
import app.cl0udly.data.Paths
import app.cl0udly.ui.kit.Ic
import app.cl0udly.ui.kit.Icon
import app.cl0udly.ui.kit.Txt
import app.cl0udly.ui.kit.hoverTap
import app.cl0udly.ui.theme.Oc
import kotlinx.coroutines.launch
import java.io.File

/** The account picture: the chosen photo, or the first letter of the name. */
@Composable
fun Avatar(size: Dp, modifier: Modifier = Modifier) {
    val c = Oc.c
    val path = Graph.prefs.avatarPath
    val img = if (path.isNotBlank() && File(path).isFile) rememberImage(path) else null
    Box(modifier.size(size).clip(CircleShape).background(c.surfaceHigh), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, null, Modifier.size(size), contentScale = ContentScale.Crop)
        else Txt(Graph.prefs.name.take(1).uppercase().ifBlank { "?" }, size = (size.value * 0.42f).sp, weight = FontWeight.SemiBold)
    }
}

/** A photo becomes a 512 px square (the middle of it) in our data folder. */
private fun saveAvatar(src: String): String? = runCatching {
    val img = javax.imageio.ImageIO.read(File(src)) ?: return null
    val side = minOf(img.width, img.height)
    val sq = img.getSubimage((img.width - side) / 2, (img.height - side) / 2, side, side)
    val n = minOf(512, side)
    val out = java.awt.image.BufferedImage(n, n, java.awt.image.BufferedImage.TYPE_INT_RGB)
    out.createGraphics().apply {
        setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        drawImage(sq, 0, 0, n, n, null); dispose()
    }
    val f = File(Paths.data, "avatar-${System.currentTimeMillis()}.jpg")
    f.parentFile.mkdirs()
    javax.imageio.ImageIO.write(out, "jpg", f)
    Graph.prefs.avatarPath.takeIf { it.isNotBlank() }?.let { File(it).delete() }
    f.path
}.getOrNull()

@Composable
internal fun AccountPage() {
    val c = Oc.c
    val prefs = Graph.prefs
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    Head("Account", "Your name and photo, and the OpenCode account the models come from: the same sign-in as on the phone.")
    Group("Profile") {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(72.dp, Modifier.hoverTap(CircleShape) { Pickers.files("Choose a photo") { l -> l.firstOrNull { app.cl0udly.data.Attachments.isImage(it) }?.let(::saveAvatar)?.let { prefs.avatarPath = it } } })
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Field(prefs.name, { prefs.name = it }, "Your name", Modifier.fillMaxWidth().clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 15)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button("Change photo", primary = false) { Pickers.files("Choose a photo") { l -> l.firstOrNull { app.cl0udly.data.Attachments.isImage(it) }?.let(::saveAvatar)?.let { prefs.avatarPath = it } } }
                    if (prefs.avatarPath.isNotBlank()) Button("Remove", primary = false) { File(prefs.avatarPath).delete(); prefs.avatarPath = "" }
                }
            }
        }
    }
    Group("OpenCode account") {
        var saving by remember { mutableStateOf(false) }
        var note by remember { mutableStateOf<String?>(null) }
        val go = Graph.hub.picks.count { it.provider.id == "opencode-go" }
        if (prefs.signedIn.isNotBlank()) {
            SettingRow("Signed in", if (go > 0) "OpenCode Go is on: $go models. Zen uses the same key." else "The key is saved, but OpenCode Go gave no models: check the key or the subscription.") {
                Button("Sign out", primary = false) {
                    Graph.scope.launch {
                        runCatching { Graph.api.removeAuth("opencode"); Graph.api.removeAuth("opencode-go"); Graph.api.disposeAll() }
                        prefs.signedIn = ""
                        runCatching { app.cl0udly.data.Vault.forgetAccount() }
                        Graph.hub.loadModels()
                    }
                }
            }
        } else Column(Modifier.padding(18.dp)) {
            // the key goes straight in: one field, any key the console gives (Go and Zen share it)
            Txt("OpenCode key", size = 15.sp, weight = FontWeight.Medium)
            Txt("Paste the API key from your OpenCode console. It turns on OpenCode Go and Zen; free models work without it.", size = 13.sp, color = c.textDim, lineHeight = 19.sp, modifier = Modifier.padding(top = 3.dp, bottom = 12.dp))
            fun save() {
                val k = key.trim().removeSurrounding("\"")
                if (k.isEmpty() || saving) return
                saving = true; note = null
                Graph.scope.launch {
                    val r = runCatching {
                        Graph.api.setApiKey("opencode-go", k)
                        runCatching { Graph.api.setApiKey("opencode", k) }
                        runCatching { app.cl0udly.data.CustomProviders.enable("opencode"); app.cl0udly.data.CustomProviders.enable("opencode-go") }
                        Graph.api.disposeAll()
                    }
                    Graph.hub.loadModels()
                    saving = false
                    r.onSuccess {
                        prefs.signedIn = "opencode"; key = ""
                        runCatching { app.cl0udly.data.Vault.save() }
                        val n = Graph.hub.picks.count { it.provider.id == "opencode-go" }
                        Graph.hub.toasts.tryEmit(if (n > 0) "Signed in: $n OpenCode Go models" else "Key saved")
                    }.onFailure { note = it.message ?: "Could not save the key" }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Field(key, { key = it; note = null }, "Paste the key", Modifier.weight(1f).clip(Oc.round(10.dp)).border(1.dp, c.border, Oc.round(10.dp)).padding(12.dp)
                    .onPreviewKeyEvent { e -> if (e.type == KeyEventType.KeyDown && e.key == Key.Enter) { save(); true } else false }, size = 14, mask = true)
                Spacer(Modifier.width(8.dp))
                Button(if (saving) "Saving…" else "Sign in", primary = key.isNotBlank() && !saving) { save() }
                Spacer(Modifier.width(8.dp))
                Button("Get a key", primary = false) { Desktop.open("https://opencode.ai/auth") }
            }
            note?.let { Txt(it, size = 13.sp, color = c.warn, modifier = Modifier.padding(top = 8.dp)) }
        }
        SettingRow("Other providers", "Anthropic, OpenAI, Google, OpenRouter and more, with your own keys.", last = true) {
            Button("Open Models", primary = false) { Nav.settings = "models" }
        }
    }
    var backingUp by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<File?>(null) }
    Group("Backup") {
        SettingRow("Back up now", "Saves your settings, sign-ins, memory, rules, custom languages and skills to a zip in Downloads.") {
            Button(if (backingUp) "Saving…" else "Back up", primary = false) {
                if (!backingUp) {
                    backingUp = true
                    Graph.scope.launch {
                        val home = File(System.getProperty("user.home"))
                        val dir = File(home, "Downloads").takeIf { it.isDirectory } ?: home
                        val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss").format(java.util.Date())
                        val out = File(dir, "cl0udly-backup-$stamp.zip")
                        runCatching { app.cl0udly.data.Backup.exportZip(out) }
                            .onSuccess { Graph.hub.toasts.tryEmit("Backup saved: ${out.absolutePath}") }
                            .onFailure { Graph.hub.toasts.tryEmit("Backup failed: ${it.message.orEmpty()}") }
                        backingUp = false
                    }
                }
            }
        }
        SettingRow("Restore from a backup", "Puts settings, sign-ins, memory and rules back from a backup zip. Close and open cl0udly afterwards.", last = true) {
            Button("Restore", primary = false) {
                Pickers.files("Choose a cl0udly backup") { list -> list.firstOrNull()?.let { confirmRestore = File(it) } }
            }
        }
    }
    confirmRestore?.let { f ->
        RestoreDialog(f, { confirmRestore = null }) {
            confirmRestore = null
            Graph.scope.launch {
                runCatching { app.cl0udly.data.Backup.importZip(f) }
                    .onSuccess { Graph.hub.toasts.tryEmit("Backup restored. Close and open cl0udly to load it.") }
                    .onFailure { Graph.hub.toasts.tryEmit("Restore failed: ${it.message.orEmpty()}") }
            }
        }
    }
}

@Composable
private fun RestoreDialog(file: File, onDismiss: () -> Unit, onYes: () -> Unit) {
    val c = Oc.c
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.width(480.dp).clip(Oc.round(16.dp)).background(c.surface).border(1.dp, c.border, Oc.round(16.dp)).padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Txt("Restore from ${file.name}?", size = 18.sp, weight = FontWeight.SemiBold, family = Oc.heading)
            Txt("Your current settings are saved next to prefs.json as prefs.json.bak. Sign-ins, memory and rules are replaced by the ones in the backup; chats and projects are not touched.", size = 14.sp, color = c.textDim, lineHeight = 20.sp)
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                Button("Cancel", primary = false) { onDismiss() }
                Button("Restore", danger = true) { onYes() }
            }
        }
    }
}

@Composable
internal fun MemoryPage() {
    val c = Oc.c
    val prefs = Graph.prefs
    var tick by remember { mutableIntStateOf(0) }
    var shelf by remember { mutableStateOf("about-me") }
    var fact by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    Head("Memory", "Things cl0udly remembers about you between chats, kept as plain notes in ${Paths.memory.path.replace(System.getProperty("user.home"), "~")}. Turn it off for one chat from the chat's menu.")
    Group {
        SettingRow("Use memory", "Remembered notes go with every message; off means nothing is read or saved.") { Toggle(prefs.memoryOn) { prefs.memoryOn = it } }
        SettingRow("Saving", "Ask: it offers what it heard about you as a card, you tap Remember. Only when asked: it saves when you say \"remember\".", last = true) {
            Segmented(listOf("ask" to "Ask", "auto" to "On its own", "off" to "Only when asked"), prefs.memoryMode) { prefs.memorySave = it }
        }
    }
    @Suppress("UNUSED_EXPRESSION") tick
    val shelves = Memory.shelves()
    Group("What it remembers") {
        if (shelves.all { Memory.facts(it).isEmpty() }) SettingRow("Nothing yet", "Tell cl0udly about yourself, or add a note below.", last = true) { }
        shelves.forEach { f ->
            val facts = Memory.facts(f)
            if (facts.isEmpty()) return@forEach
            Txt(f.nameWithoutExtension.replace('-', ' ').replaceFirstChar { it.uppercase() }, size = 13.sp, color = c.textDim, weight = FontWeight.Medium, modifier = Modifier.padding(start = 18.dp, top = 14.dp, bottom = 2.dp))
            facts.forEach { line ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Txt(line, size = 14.sp, modifier = Modifier.weight(1f), lineHeight = 20.sp)
                    Box(Modifier.size(28.dp).hoverTap(Oc.round(6.dp)) { Memory.removeFact(f, line); tick++ }, contentAlignment = Alignment.Center) { Icon(Ic.Trash, 14.dp, c.textDim) }
                }
            }
        }
    }
    Group("Add a note") {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(shelf, { shelf = it }, "shelf", Modifier.width(130.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
            Spacer(Modifier.width(8.dp))
            Field(fact, { fact = it }, "I prefer short answers in Russian", Modifier.weight(1f).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
            Spacer(Modifier.width(8.dp))
            Button("Add", primary = fact.isNotBlank()) { if (fact.isNotBlank()) { Memory.addFact(shelf, fact); fact = ""; tick++ } }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // a memory export from Claude (zip) or a folder of notes comes in as shelves; export is a zip in Downloads
        Button("Import…", primary = false) {
            Pickers.files("Import memory: a .zip or .md files") { list -> importMemory(list); tick++ }
        }
        Button("Export", primary = false) { exportMemory() }
        Button("Open the folder", primary = false) { Memory.ensure(); Desktop.open(Paths.memory.absolutePath) }
        if (!confirm) Button("Forget everything", primary = false) { confirm = true }
        else Button("Yes, delete all notes", danger = true) { Memory.forgetAll(); confirm = false; tick++ }
    }
}

@Composable
internal fun HelpersPage() {
    val c = Oc.c
    val prefs = Graph.prefs
    val scope = rememberCoroutineScope()
    fun apply() = Graph.scope.launch { Helpers.sync() }
    Head("Orchestra", "How cl0udly works, alone or with players. Each plays its own part and reports back; the score in the chat shows who worked and when.")
    val on = prefs.orchestra
    val stage = Helpers.READY.map { StagePlayer(it.agent, app.cl0udly.data.I18n.t(it.name)) } + Helpers.chosen().map { StagePlayer(Helpers.nameOf(it), Helpers.meta(it.key).first.ifBlank { it.label }) }
    OrchestraStage(stage, on)
    Segmented(listOf("off" to "Solo", "on" to "Orchestra"), if (on) "on" else "off") { prefs.orchestra = it == "on"; apply() }
    Txt(
        if (on) "cl0udly conducts: it splits a big task, the players work side by side, then the work is checked and put together. Small tasks it does alone."
        else "One agent does everything, step after step.",
        size = 14.sp, color = c.textDim, lineHeight = 20.sp, modifier = Modifier.padding(top = 10.dp, bottom = 18.dp),
    )
    Group {
        SettingRow("How deep the players think", "Deeper takes longer and spends more tokens. A model without the chosen level takes its closest one.") {
            Segmented(app.cl0udly.data.Levels.FOR_PLAYERS, prefs.teamThinking) { prefs.teamThinking = it; apply() }
        }
        SettingRow("Start without asking", "Players on another model begin at once. Paid models spend your money", last = true) {
            Toggle(prefs.helperFreely) { prefs.helperFreely = it; apply() }
        }
    }
    Group("Working style") {
        SettingRow("Brief, and checks every step", "Shorter replies and fewer tokens; re-reads its edits and runs the checks before handing work back.") {
            Toggle(prefs.brainStyle) { prefs.brainStyle = it; Helpers.writeSettings() }
        }
        SettingRow("Long tool output", "Cut to its beginning and end; the full text goes to a file it can read in parts. Saves tokens.") {
            Segmented(listOf("0" to "Keep", "8000" to "8k", "12000" to "12k", "20000" to "20k"), prefs.brainPrune) { prefs.brainPrune = it; Helpers.writeSettings() }
        }
        SettingRow("Time limit for commands", "Stops a command that hangs.", last = true) {
            Segmented(COMMAND_LIMITS, prefs.commandMinutes) { prefs.commandMinutes = it; Helpers.writeSettings() }
        }
    }
    Group("Pictures") {
        SettingRow("Who draws them", when (prefs.pictures) {
            "free" -> "Pollinations draws them, without an account and one at a time. It gets the description of the picture."
            "off" -> "The agent doesn't make pictures."
            else -> "Drawn with your key from Providers. Each picture costs money there."
        }, last = true) {
            Segmented(PICTURES, prefs.pictures) { prefs.pictures = it; Helpers.writeSettings() }
        }
    }
    Group("Helpers at once") {
        SettingRow("At most", "How many helpers it may start in one go.", last = true) {
            Segmented((1..5).map { "$it" to "$it" }, prefs.helperParallel) { prefs.helperParallel = it; Helpers.writeSettings() }
        }
    }
    // names and roles are typed letter by letter: the server's config is updated once typing stops
    var metaRev by remember { mutableIntStateOf(0) }
    LaunchedEffect(metaRev) { if (metaRev > 0) { kotlinx.coroutines.delay(800); Helpers.sync() } }
    Group("Models that may help") {
        val picks = Graph.hub.picks.filter { it.key !in prefs.hiddenModelSet }
        if (picks.isEmpty()) SettingRow("No models yet", "Connect a provider in Models.", last = true) { }
        picks.forEachIndexed { i, p ->
            val on = p.key in prefs.helperModelList
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(p.label, size = 15.sp, maxLines = 1)
                    Txt("${p.provider.name}, ${Helpers.cost(p)}", size = 13.sp, color = c.textDim, maxLines = 1)
                }
                if (on) {
                    Segmented(listOf("ask" to "Ask first", "always" to "Always"), if (p.key in prefs.helperAlwaysSet) "always" else "ask") { prefs.setHelperAlways(p.key, it == "always"); apply() }
                    Spacer(Modifier.width(12.dp))
                }
                Toggle(on) { prefs.toggleHelper(p.key); if (!on) Helpers.justAdded = p.key; apply() }
            }
            if (on) Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                var n by remember(p.key) { mutableStateOf(Helpers.meta(p.key).first) }
                var r by remember(p.key) { mutableStateOf(Helpers.meta(p.key).second) }
                Field(n, { n = it; Helpers.setMeta(p.key, n, r); metaRev++ }, "Name, e.g. Reviewer", Modifier.width(180.dp).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
                Field(r, { r = it; Helpers.setMeta(p.key, n, r); metaRev++ }, "What it does, e.g. checks the change and runs the tests", Modifier.weight(1f).clip(Oc.round(8.dp)).border(1.dp, c.border, Oc.round(8.dp)).padding(10.dp), size = 14)
            }
            if (i != picks.lastIndex) Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(1.dp).background(c.border.copy(alpha = 0.6f)))
        }
    }
    Txt(
        "The main agent can change this team itself too: ask it to add, rename or switch off a helper. Click a helper's cloud above the field to see its task, its thinking and its steps.",
        size = 13.sp, color = c.textDim, modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
    )
}

/** Zips and .md files picked in Import: zips are unpacked, everything goes onto the shelves. */
internal fun importMemory(paths: List<String>) {
    runCatching {
        val tmp = kotlin.io.path.createTempDirectory("cl0udly-mem").toFile()
        paths.map(::File).forEach { f ->
            if (f.extension.lowercase() == "zip") f.inputStream().use { app.cl0udly.data.MemoryIO.unzip(it, tmp) }
            else if (f.isDirectory) f.copyRecursively(File(tmp, f.name), overwrite = true)
            else f.copyTo(File(tmp, f.name), overwrite = true)
        }
        val n = app.cl0udly.data.MemoryIO.import(tmp, Paths.memory)
        tmp.deleteRecursively()
        Graph.hub.toasts.tryEmit("Imported $n notes into memory")
    }.onFailure { Graph.hub.toasts.tryEmit("Couldn't import: ${it.message}") }
}

internal fun exportMemory() {
    runCatching {
        val home = System.getProperty("user.home")
        val dir = listOf("$home/Загрузки", "$home/Downloads").firstOrNull { File(it).isDirectory } ?: home
        val out = File(dir, "cl0udly-memory-${java.time.LocalDate.now()}.zip")
        out.outputStream().use { app.cl0udly.data.MemoryIO.zip(Paths.memory, it) }
        Graph.hub.toasts.tryEmit("Saved to ${out.path.replace(home, "~")}")
    }.onFailure { Graph.hub.toasts.tryEmit("Couldn't export: ${it.message}") }
}


/** Minutes one command may run; "0" is no limit of ours. */
/** Who draws when the agent makes a picture. A key costs money, so it is chosen here by hand. */
val PICTURES = listOf("free" to "Free", "google" to "Google", "openai" to "OpenAI", "openrouter" to "OpenRouter", "off" to "Off") // i18n-ignore

val COMMAND_LIMITS = listOf("2" to "2 min", "10" to "10 min", "30" to "30 min", "0" to "No limit")
