package dev.uem.em.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import dev.uem.em.game.BoxStore
import dev.uem.em.model.Fixture
import dev.uem.em.model.MatchRecord
import dev.uem.em.model.World
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Retain the open series for draft and replay context even if another report evicts its weekly page. */
internal val LocalMatchRecord = staticCompositionLocalOf<MatchRecord?> { null }
internal class MatchPage(val record: MatchRecord?, val notice: String? = null)

@Composable
internal fun matchPage(w: World, f: Fixture): MatchPage {
    val cached = BoxStore.cached(w, f.id)
    if (cached != null || f.page < 0) return MatchPage(cached)
    return key(w, f.id, f.page, w.pagesName()) {
        produceState(MatchPage(null, "Reading the box score…")) {
            value = withContext(Dispatchers.IO) {
                try {
                    MatchPage(BoxStore.get(w, f.id))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    CrashLog.write(e, "Reading box score page ${f.page}")
                    MatchPage(null, "Could not read this box score. The saved result is unchanged.")
                }
            }
        }.value
    }
}
