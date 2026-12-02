package dev.uem.em.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Generated art for fictional content, drawn to build/screens/art-gallery.png: characters (by class, themed by an
 * element in the name), items, runes / emblems, spells and neutral objectives. Also checks the name → element rules.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w420dp-h2600dp-xhdpi")
class ArtGalleryShotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun themes() {
        assertEquals(ArtTheme.Glyph.FROST, ArtTheme.glyphOf("Frostfang"))
        assertEquals(ArtTheme.Glyph.FLAME, ArtTheme.glyphOf("Emberheart Tome"))
        assertEquals("not 'price'", null, ArtTheme.glyphOf("Price"))
        assertEquals("Flash is a blink, not fire", ArtTheme.Glyph.SPIRAL, ArtTheme.glyphOf("Flash"))
        assertEquals(ArtTheme.Glyph.BEAST, ArtTheme.glyphOf("Infernal Drake"))
        assertEquals(ArtTheme.Glyph.SHIELD, ArtTheme.glyphOf("Protector's Vow"))
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test fun gallery() {
        val chars = listOf("Emberclaw" to "Fighter", "Frostwhisper" to "Mage", "Stormcaller" to "Marksman", "Thornveil" to "Support", "Duskblade" to "Assassin", "Ironbulwark" to "Tank", "Kaelos" to "Mage", "Seraphine Dawn" to "Support")
        val items = listOf("Frostfang" to "physical", "Emberheart Tome" to "magical", "Stormcaller's Bow" to "physical", "Verdant Aegis" to "defense", "Shadowveil Cloak" to "magical", "Sunforge Gauntlet" to "physical", "Tidebreaker Boots" to "movement", "Gilded Crown" to "support", "Vial of Venom" to "physical", "Hunter's Machete" to "jungle")
        val runes = listOf("Lunar Eclipse", "Crystal Focus", "Blood Pact", "Chrono Shift", "Warlord's Wrath", "Gale Step", "Starfall", "Grasp of Roots")
        val spells = listOf("Blink", "Smite", "Heal", "Ignite", "Barrier", "Purify")
        val objs = listOf("Ember Drake", "Abyssal Lord", "Stone Golem", "Tide Turtle", "Storm Wyrm", "Rift Herald")
        rule.setContent {
            Column(Modifier.background(Ui.bg).padding(12.dp)) {
                @androidx.compose.runtime.Composable
                fun Row(title: String, content: @androidx.compose.runtime.Composable () -> Unit) {
                    Text(title, color = Ui.text, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
                }
                @androidx.compose.runtime.Composable
                fun Cell(label: String, art: @androidx.compose.runtime.Composable () -> Unit) {
                    Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        art(); Text(label, color = Color(0xFFB8C0D8), fontSize = 9.sp, textAlign = TextAlign.Center, maxLines = 2)
                    }
                }
                for ((game, style) in listOf("LoL" to ArtStyle.PAINTED, "Wild Rift" to ArtStyle.POLISHED, "Dota 2" to ArtStyle.GRITTY, "MLBB" to ArtStyle.VIVID, "HoK" to ArtStyle.EASTERN, "Valorant" to ArtStyle.FLAT, "CS2" to ArtStyle.REALISTIC))
                    Row("$game characters") { for ((n, c) in chars.take(5)) Cell("$n · $c") { GenPortrait((game + n).hashCode(), 64.dp, c, n, style) } }
                for ((game, tid) in listOf("LoL" to "lol", "Wild Rift" to "wildrift", "Dota 2" to "dota2", "MLBB" to "mlbb", "HoK" to "hok"))
                    Row("$game items") { for ((n, t) in items.take(5)) Cell(n) { GenItemArt(n, n, t, 52.dp, tid) } }
                Row("Runes / emblems (round, hex) and a facet") { runes.forEachIndexed { i, n -> Cell(n) { GenIcon(n, listOf(n), 52.dp, if (i % 3 == 0) IconFrame.ROUND else if (i % 3 == 1) IconFrame.HEX else IconFrame.DIAMOND, ArtTheme.Glyph.GEM) } } }
                Row("Spells") { for (n in spells) Cell(n) { GenIcon(n, listOf(n), 52.dp, IconFrame.SQUARE, ArtTheme.Glyph.ORB) } }
                Row("Neutral objectives") { for (n in objs) Cell(n) { GenIcon(n, listOf(n), 52.dp, IconFrame.ROUND, ArtTheme.Glyph.BEAST) } }
                Row("Weapons") { for ((i, c) in listOf("Rifle", "Sniper", "SMG", "Pistol", "Shotgun").withIndex()) Cell(c) { GenWeapon(i * 7 + 3, 56.dp, c) } }
            }
        }
        rule.waitForIdle()
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        File("build/screens").mkdirs()
        File("build/screens/art-gallery.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
