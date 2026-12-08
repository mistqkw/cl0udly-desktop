package app.cl0udly.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.cl0udly.Graph
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * The chess game with the cloud. One game at a time; every move is saved, so it waits for you after the app
 * is closed. The rival is the built-in engine at a level, or a model you pick: then the model chooses its moves
 * itself and talks like an opponent across the board. Talk can be turned off; the engine also talks, with
 * ready lines, which costs nothing.
 */
object ChessGame {
    /** Bumped on every change, so the board redraws. */
    var version by mutableIntStateOf(0)
        private set
    var pos = Chess.Position()
        private set
    /** The moves so far, as "e2e4", for saving, and as "Nf3", for the list. */
    val moves = ArrayList<String>()
    val sans = ArrayList<String>()
    private val played = ArrayList<Int>()
    var youBlack by mutableStateOf(false)
        private set
    /** "engine" or "provider/model". */
    var rival by mutableStateOf("engine")
        private set
    var level by mutableIntStateOf(3)
        private set
    var talk by mutableStateOf(true)
        private set
    var thinking by mutableStateOf(false)
        private set
    /** What the rival said last, and the mood its face shows. */
    var line by mutableStateOf("")
        private set
    var mood by mutableStateOf("idle")
        private set
    var resigned by mutableStateOf<Boolean?>(null)   // who resigned: true = you
        private set
    private var job: Job? = null
    private var turns = 0
    private var loaded = false

    fun load() {
        if (loaded) return
        loaded = true
        val o = runCatching { Json.parseToJsonElement(Graph.prefs.chessGame) as JsonObject }.getOrNull()
        if (o == null) { newGame(false, "engine", 3); return }
        youBlack = (o["black"] as? JsonPrimitive)?.content == "true"
        rival = (o["rival"] as? JsonPrimitive)?.content ?: "engine"
        level = (o["level"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 3
        talk = (o["talk"] as? JsonPrimitive)?.content != "false"
        line = (o["line"] as? JsonPrimitive)?.content.orEmpty()
        resigned = (o["resigned"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
        pos = Chess.Position()
        moves.clear(); sans.clear(); played.clear()
        (o["moves"] as? JsonArray)?.forEach { e ->
            val m = pos.parse((e as JsonPrimitive).content) ?: return@forEach
            sans.add(pos.san(m)); moves.add(Chess.uci(m)); played.add(m); pos.play(m)
        }
        version++
        rivalTurnIfDue()
    }

    private fun save() {
        Graph.prefs.chessGame = buildJsonObject {
            put("black", youBlack); put("rival", rival); put("level", level); put("talk", talk); put("line", line)
            resigned?.let { put("resigned", it) }
            put("moves", buildJsonArray { moves.forEach { add(it) } })
        }.toString()
    }

    fun newGame(black: Boolean, rival: String, level: Int) {
        job?.cancel(); thinking = false
        youBlack = black; this.rival = rival; this.level = level.coerceIn(1, 5)
        pos = Chess.Position(); moves.clear(); sans.clear(); played.clear(); resigned = null
        mood = "idle"
        line = if (talk) say(ChessTalk.hello) else ""
        version++; save()
        rivalTurnIfDue()
    }

    fun talkOn(on: Boolean) { talk = on; if (!on) line = ""; save() }

    val over: Chess.End get() = pos.end()
    val finished: Boolean get() = resigned != null || over != Chess.End.None
    val yourTurn: Boolean get() = !finished && !thinking && pos.black == youBlack

    fun lastMove(): Int? = played.lastOrNull()

    /** The player's move; the rival answers on its own. */
    fun play(m: Int) {
        if (!yourTurn) return
        val before = pos.copy()
        record(m)
        react(before, m, mine = true)
        rivalTurnIfDue()
    }

    private fun record(m: Int) {
        sans.add(pos.san(m)); moves.add(Chess.uci(m)); played.add(m); pos.play(m)
        version++; save()
    }

    /** Takes back your last move and the rival's answer. */
    fun takeBack() {
        if (moves.isEmpty()) return
        // while the rival thinks, only your move goes back
        if (thinking) { job?.cancel(); thinking = false }
        val n = if (pos.black == youBlack) 2 else 1
        repeat(n.coerceAtMost(moves.size)) { pos.takeBack(); moves.removeAt(moves.size - 1); sans.removeAt(sans.size - 1); played.removeAt(played.size - 1) }
        resigned = null
        version++; save()
        rivalTurnIfDue()
    }

    fun resign() {
        if (finished) return
        job?.cancel(); thinking = false
        resigned = true
        mood = "happy"
        if (talk) line = say(ChessTalk.youResigned)
        version++; save()
    }

    private fun rivalTurnIfDue() {
        if (finished || pos.black == youBlack || thinking) return
        thinking = true
        val turn = ++turns
        job = Graph.scope.launch {
            try {
                val started = System.currentTimeMillis()
                val snapshot = pos.copy()
                val (m, said) = if (rival == "engine") withContext(Dispatchers.Default) { Chess.Engine.best(snapshot, level) } to null
                    else askModel(snapshot)
                // a move that comes at once feels like a machine: wait a little
                val left = 450 - (System.currentTimeMillis() - started)
                if (left > 0) delay(left)
                val move = m ?: return@launch
                val before = pos.copy()
                record(move)
                react(before, move, mine = false)
                if (said != null && talk) { line = said; save() }
            } finally {
                // a cancelled turn must not clear the flag of the one that replaced it
                if (turn == turns) thinking = false
                version++
            }
        }
    }

    /** The engine's ready lines: after captures, checks and the end of the game. */
    private fun react(before: Chess.Position, m: Int, mine: Boolean) {
        val end = pos.end()
        val youWon = end == Chess.End.Checkmate && pos.black != youBlack
        mood = when {
            end == Chess.End.Checkmate -> if (youWon) "angry" else "happy"
            end != Chess.End.None -> "idle"
            mine && Chess.flags(m) and Chess.CAPTURE != 0 -> "surprised"
            !mine && Chess.flags(m) and Chess.CAPTURE != 0 -> "happy"
            else -> mood
        }
        if (!talk || rival != "engine" && end == Chess.End.None) { version++; return }
        val taken = before.board[Chess.dest(m)].let { Chess.kind(it) }
        val pick = when {
            end == Chess.End.Checkmate -> if (youWon) ChessTalk.youWon else ChessTalk.iWon
            end != Chess.End.None -> ChessTalk.draw
            mine && taken == Chess.QUEEN -> ChessTalk.lostQueen
            mine && taken != 0 && Chess.worth(taken) >= 3 -> ChessTalk.lostPiece
            !mine && taken != 0 && Chess.worth(taken) >= 3 -> ChessTalk.tookPiece
            pos.inCheck() && !mine -> ChessTalk.check
            pos.inCheck() && mine -> ChessTalk.inCheck
            Math.random() < 0.18 && !mine -> ChessTalk.idle
            else -> null
        }
        if (pick != null) { line = say(pick); save() }
        version++
    }

    private fun say(list: List<String>) = I18n.t(list.random())

    // ---------- a model as the rival ----------

    private val DIR: String get() = System.getProperty("java.io.tmpdir")

    private fun language() = when (I18n.code) { "ru" -> "Russian"; "pt" -> "Brazilian Portuguese"; else -> "English" }

    /** Asks the picked model for its move; an answer it can't play is replaced by the engine's move. */
    private suspend fun askModel(p: Chess.Position): Pair<Int?, String?> {
        val (pid, mid) = rival.split('/', limit = 2).let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        val legal = p.legal()
        val you = if (youBlack) "Black" else "White"
        val me = if (youBlack) "White" else "Black"
        // i18n-ignore-start
        val prompt = buildString {
            appendLine("We are playing chess. You are $me, the user is $you. It is your move.")
            appendLine("Position (FEN): ${p.fen()}")
            appendLine("Moves so far: " + (sans.chunked(2).mapIndexed { i, pair -> "${i + 1}. " + pair.joinToString(" ") }.joinToString(" ").ifBlank { "none" }))
            appendLine("Your legal moves (UCI): " + legal.joinToString(" ") { Chess.uci(it) })
            if (line.isNotBlank()) appendLine("You said last: \"$line\"")
            appendLine()
            if (talk) {
                appendLine("Answer with JSON only: {\"move\": \"<one move from the list>\", \"say\": \"<one short line to your opponent>\"}.")
                appendLine("The line is friendly trash talk across the board, like a cheeky rival: react to the position and the user's last move, at most 15 words, in ${language()}, no emoji.")
            } else appendLine("Answer with JSON only: {\"move\": \"<one move from the list>\"}.")
            appendLine("Play to win. Do not use tools.")
        }
        // i18n-ignore-end
        val text = ask(pid, mid, prompt) ?: return withContext(Dispatchers.Default) { Chess.Engine.best(p, 3) } to null
        val move = Regex("\"move\"\\s*:\\s*\"([a-h][1-8][a-h][1-8][nbrq]?)\"", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
            ?: Regex("\\b([a-h][1-8][a-h][1-8][nbrq]?)\\b").find(text)?.groupValues?.get(1)
        val said = Regex("\"say\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(text)?.groupValues?.get(1)?.replace("\\\"", "\"")?.trim()?.take(160)
        val m = move?.let { p.parse(it) } ?: withContext(Dispatchers.Default) { Chess.Engine.best(p, 3) }
        return m to said?.takeIf { it.isNotBlank() }
    }

    /** One question in a session of its own, deleted right after, so nothing shows in the chat list. */
    private suspend fun ask(pid: String, mid: String, prompt: String): String? {
        val api = Graph.api
        val s = runCatching { api.createSession(DIR, "Chess") }.getOrNull() ?: return null
        HiddenSessions.add(s.id)
        try {
            api.promptAsync(s.id, DIR, buildJsonArray { add(buildJsonObject { put("type", "text"); put("text", prompt) }) }, pid, mid, null, null)
            return withTimeoutOrNull(60_000) {
                var text: String? = null
                while (text == null) {
                    delay(1200)
                    val a = runCatching { api.messages(s.id, DIR, 10) }.getOrNull()?.lastOrNull { !it.info.isUser } ?: continue
                    if (a.info.errorMessage != null) break
                    if (a.info.time.completed != null) text = a.parts.filter { it.type == "text" }.joinToString("\n") { it.text }
                }
                text
            }
        } catch (_: Exception) {
            return null
        } finally {
            runCatching { api.abort(s.id, DIR) }
            runCatching { api.deleteSession(s.id, DIR) }
        }
    }
}

/** What the cloud says across the board when the engine plays. */
object ChessTalk {
    val hello = listOf("Let's play. I've been practising on clouds.", "Your move. No pressure. Some pressure.", "I'll go easy on you. Maybe.", "Chess? My favourite weather.")
    val lostPiece = listOf("Hey, I needed that!", "Okay, that one hurt.", "I'll remember this.", "Fine. Take it. See if I care.")
    val lostQueen = listOf("My queen! You monster.", "That was my favourite piece.", "Not the queen…")
    val tookPiece = listOf("Mine now.", "Thanks for the snack.", "You left that one for me, right?", "Oops. For you.")
    val check = listOf("Check.", "Check! Where to now?", "Knock knock. Check.")
    val inCheck = listOf("Rude.", "I see you.", "Okay, okay, I'm moving.")
    val idle = listOf("Hmm. Interesting.", "I see what you're doing.", "Brave move.", "Is that your final answer?", "I've seen worse. Not often.")
    val youWon = listOf("Checkmate… You got me. Rematch?", "Well played. I'm raining now.", "You win. I demand a rematch.")
    val iWon = listOf("Checkmate! Cloud wins.", "Checkmate. Good game, though.", "And that's mate. Again?")
    val draw = listOf("A draw. Nobody cries today.", "Draw. Fair enough.")
    val youResigned = listOf("Giving up already? I'll take it.", "A win is a win. Again?")
}
