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
import androidx.compose.ui.Alignment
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
    var completed by mutableIntStateOf(0)
        private set
    var scheduled by mutableIntStateOf(0)
        private set
    private fun report(count:Int,total:Int) {
        scheduled=total
        completed=count
    }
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
        completed=0
        scheduled=0
        busy = true
        viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { io() }
                accept(result)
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
    fun advance(s: Session) = work({ db.continueCareer(s,::report) }) { session = it }
    private fun prepare(s: Session, score: Score): Pair<Match, ArtBook?> {
        val replay = Engine.replay(s.world, score)
        val atlas = if (replay.scenes.isEmpty()) null else ArtBook(getApplication<Application>().resources, score.fixture.game,score.version>=4,
            replay.scenes.first().frames.first().field?.district, replay.scenes.first().frames.first().field?.basin ?: Basin.ESTUARY)
        replay.scenes.firstOrNull()?.frames?.firstOrNull()?.field?.takeIf { it.extended }?.let { atlas?.ground(it) }
        return replay to atlas
    }
    private fun present(show: Pair<Match, ArtBook?>, play: Boolean) {
        autoplay = play
        book = show.second
        match = show.first
    }
    fun watch(s: Session, score: Score) = work({ prepare(s,score) }) { present(it,false) }
    fun practice(s:Session,d:District)=work({
        val c=s.state
        val fixture=Fixture(Sport.WIRE,c.year,c.week,c.mine,c.mine xor 1,d.name)
        val match=Engine.play(s.world,fixture,c.orders[Sport.WIRE.ordinal],Orders(Plan.CONTROL),true)
        match to ArtBook(getApplication<Application>().resources,Sport.WIRE,true,d).apply {
            ground(match.scenes.first().frames.first().field!!)
        }
    }) { present(it,true) }
    fun watchWeek(s: Session, sport: Sport) {
        if (busy) return
        completed=0
        scheduled=0
        busy = true
        viewModelScope.launch {
            try {
                val after = withContext(Dispatchers.IO) { db.continueCareer(s,::report) }
                // Publish the committed week even if decoding artwork later fails.
                session = after
                val score = after.last[sport.ordinal] ?: return@launch
                if (score.fixture.year == s.state.year && score.fixture.week == s.state.week)
                    present(withContext(Dispatchers.IO) { prepare(after,score) },true)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (e: Exception) {
                android.util.Log.e("V3", "Watch week failed", e)
                error = e.localizedMessage ?: "Unable to show this match"
            } finally { busy = false }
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
                if (vm.busy) {
                    val bar=Modifier.fillMaxWidth().testTag("saving")
                    if (vm.scheduled==0) LinearProgressIndicator(bar)
                    else Column(Modifier.fillMaxWidth().background(ink.background)) {
                        Text(if (vm.completed==vm.scheduled) "Saving results…" else
                            "Playing matches  ${vm.completed} / ${vm.scheduled}", Modifier.align(Alignment.CenterHorizontally))
                        LinearProgressIndicator(progress={ vm.completed.toFloat()/vm.scheduled.coerceAtLeast(1) }, modifier=bar)
                    }
                }
                BackHandler(vm.busy) { /* A week is committed atomically. */ }
            }
        }
        vm.error?.let { reason ->
            AlertDialog(onDismissRequest = { vm.error = null }, title = { Text("Action interrupted") },
                text = { Text(reason) }, confirmButton = { TextButton({ vm.error = null }) { Text("Close") } })
        }
    }
}
