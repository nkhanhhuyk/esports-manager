package dev.uem.em.ui

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import dev.uem.em.game.BoxStore
import dev.uem.em.model.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MatchPageTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private fun career(name: String) = World(name, name, 50, 2027, listOf("lol")).apply {
        fixtures.add(Fixture(0, 0, 0, "lol", day, 0, 1, 1, done = true, scoreA = 1, page = 1))
    }

    @Test fun separateCareersBackgroundReadAndDamage() {
        val first = career("one")
        val second = career("two")
        val bad = career("bad")
        val previous = BoxStore.store
        val threads = java.util.concurrent.CopyOnWriteArrayList<Boolean>()
        try {
            BoxStore.forget(1)
            BoxStore.store = object : BoxStore.PageStore {
                override fun write(saveName: String, page: Int, records: List<MatchRecord>) = error("Read only")
                override fun read(saveName: String, page: Int): List<MatchRecord> {
                    threads.add(Looper.myLooper() == Looper.getMainLooper())
                    if (saveName == "bad") throw java.io.IOException("Broken page")
                    return listOf(MatchRecord(0, 50, listOf(GameRecord(0, 800, saveName, lines = emptyList()))))
                }
            }
            val selected = androidx.compose.runtime.mutableStateOf(first)
            rule.setContent {
                val w = selected.value
                val result = matchPage(w, w.fixtures.first())
                Text(result.notice ?: result.record?.games?.first()?.mapId.orEmpty())
            }
            fun expect(value: String) = rule.waitUntil(15_000) {
                rule.onAllNodesWithText(value, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            expect("one")
            assertNull(BoxStore.cached(second, 0))
            rule.runOnIdle { selected.value = second }
            expect("two")
            rule.runOnIdle { selected.value = bad }
            expect("Could not read")
            assertEquals(listOf(false, false, false), threads.toList())
        } finally {
            BoxStore.store = previous
            BoxStore.forget(1)
        }
    }
}
