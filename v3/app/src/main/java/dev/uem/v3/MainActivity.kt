package dev.uem.v3

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { V3(viewModel()) }
    }
}

class Manager(app: Application) : AndroidViewModel(app) {
    private val db = Vault(app)
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
    var slots by mutableStateOf(emptyList<Slot>())
        private set
    var preview by mutableStateOf<Universe?>(null)
    var session by mutableStateOf<Session?>(null)
        private set
    internal var book: ArtBook? = null
        private set
    var autoplay = false
        private set
    var match by mutableStateOf<Match?>(null)
    var game by mutableStateOf(Sport.TIDE)
    var club by mutableStateOf<Int?>(null)
    var player by mutableStateOf<Player?>(null)

    init { library() }
    private fun <T> work(io: () -> T, accept: (T) -> Unit) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                accept(withContext(Dispatchers.IO) { io() })
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                android.util.Log.e("V3", "Career operation failed", e)
                error = e.localizedMessage ?: "Unable to complete this action."
            } finally { busy = false }
        }
    }
    fun library() = work({ db.slots() }) { slots = it; session = null; preview = null; match = null }
    fun generate(seed: String, year: Int) = work({ Universe(db.geography(), seed, year) }) { preview = it }
    private fun enter(s: Session) { session = s; preview = null; game = Sport.TIDE }
    fun create(w: Universe, id: Int) = work({ db.create(w, id) }, ::enter)
    fun open(id: Long) = work({ db.open(id) }, ::enter)
    fun edit(s: Session, game: Sport, value: Orders) = work({ db.edit(s, game, value) }) { session = it }
    fun advance(s: Session) = work({ db.continueCareer(s) }) { session = it }
    fun watch(s: Session, score: Score, play: Boolean = false) = work({
        val replay = Engine.replay(s.world, score)
        val atlas = if (replay.scenes.isEmpty()) null else ArtBook(getApplication<Application>().resources, score.fixture.game)
        replay to atlas
    }) {
        autoplay = play
        book = it.second
        match = it.first
    }
    fun watchWeek(s: Session, sport: Sport) {
        val c = s.state
        if (busy) return
        // Commit once, even if the activity closes before the broadcast loads.
        work({ db.continueCareer(s) }) { after ->
            session = after
            after.last[sport.ordinal]?.takeIf { it.fixture.year == c.year && it.fixture.week == c.week }?.let { score ->
                viewModelScope.launch { yield(); watch(after,score,true) }
            }
        }
    }
    fun closeShow() { match = null; book = null }
    suspend fun history(s: Session, game: Sport, year: Int, club: Int): List<Score> =
        withContext(Dispatchers.IO) { db.history(s.id, game, year, club) }
    override fun onCleared() { db.close() }
}

@Composable
fun V3(vm: Manager, dark: Boolean = isSystemInDarkTheme()) {
    MaterialTheme(colorScheme = if (dark) Night else Day) {
        Surface(Modifier.fillMaxSize(), color = ink.background) {
            Box(Modifier.safeDrawingPadding().testTag("app")) {
                val s = vm.session
                val w = vm.preview
                val m = vm.match
                val pages = rememberSaveableStateHolder()
                when {
                    s != null && m != null -> Replay(vm, s, m)
                    s != null -> pages.SaveableStateProvider(s.id) { Desk(vm, s) }
                    w != null -> Choose(vm, w)
                    else -> Library(vm)
                }
                if (s != null) {
                    vm.club?.let { ClubCard(vm, s, it) }
                    vm.player?.let { Profile(vm, s, it) }
                }
                if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth().testTag("saving"))
                BackHandler(vm.busy) { /* A week is committed atomically. */ }
            }
        }
        vm.error?.let { reason ->
            AlertDialog(onDismissRequest = { vm.error = null }, title = { Text("Action interrupted") },
                text = { Text(reason) }, confirmButton = { TextButton({ vm.error = null }) { Text("Close") } })
        }
    }
}
