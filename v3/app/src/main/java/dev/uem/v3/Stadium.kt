package dev.uem.v3

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

/** Faceted cup and tiers of arena lights, drawn at the display density. */
@Composable
fun Stadium() {
    BoxWithConstraints(Modifier.fillMaxWidth().clip(cut).background(Navy)) {
        val big = maxWidth >= 620.dp
        Canvas(Modifier.fillMaxWidth().height(if (big) 272.dp else 184.dp)) {
            val stage = Offset(size.width * .79f, size.height * .77f)
            drawRect(Brush.radialGradient(listOf(Color(0xff207585), Color(0xff132647), Navy),
                stage, size.width*.63f))
            val k = size.height/200
            translate(stage.x, stage.y) {
                scale(k, k, Offset.Zero) {
                    fun face(paint: Color, vararg points: Int) {
                        drawPath(Path().apply {
                            moveTo(points[0].toFloat(), points[1].toFloat())
                            for (p in 2 until points.size step 2) lineTo(points[p].toFloat(), points[p+1].toFloat())
                            close()
                        }, paint)
                    }
                    for (tier in 0..2) {
                        val colour = if (tier == 1) Mint else Color(0xff9078ff)
                        val y = -71f + tier * 26
                        for (i in -190..80) {
                            val x = i*3f
                            val row = y - x*x/2600
                            drawRect(colour.copy(.65f), Offset(x,row),Size(3f,2f))
                            repeat(4) { j ->
                                val h = (i * 71 + j * 719 + i*i*3 + j*i*7).and(31)
                                drawRect((if (h % 3 == 0) Color.White else colour).copy(h/50f),
                                    Offset(x+(h%3),row-4-j*4-h%4), Size(1.5f,2f))
                            }
                        }
                    }
                    for (x in listOf(-225, -112, -60, 80, 130)) {
                        face(Mint.copy(.105f), x,-146, x+3,-146, x/2+39,12, x/2-39,12)
                        drawCircle(Mint, 4f, Offset(x.toFloat(), -146f))
                        drawCircle(Color.White, 2f, Offset(x.toFloat(), -146f))
                    }
                    drawRect(Brush.verticalGradient(listOf(Navy, Color(0xff173451), Navy), -8f,45f),
                        Offset(-800f,-8f),Size(1600f,62f))
                    for (i in -20..12) drawLine(Mint.copy(.22f),Offset(i*20f,-6f),Offset(i*47f,52f),1f)
                    drawOval(Mint, Offset(-66f,-2f), Size(132f,19f))
                    drawOval(Navy, Offset(-65f,-5f), Size(130f,19f))
                    drawOval(Color(0xff2c506d), Offset(-54f,-7f), Size(108f,13f))
                    val silver = Color(0xffaccfe6)
                    val steel = Color(0xff395574)
                    val dark = Color(0xff11203a)
                    val shine = Color(0xfff3ffff)
                    face(steel, -30,1, -22,-13, 22,-13, 30,1)
                    face(Mint, -26,-5, -25,-8, 25,-8, 26,-5)
                    face(silver,-19,-13, 1,-63, 20,-13)
                    face(steel,-4,-13, 1,-63, 20,-13)
                    face(shine,-14,-13, 0,-58, -6,-13)
                    face(dark,0,-28,-48,-118,0,-95,48,-118)
                    face(shine,-48,-118,-30,-99,0,-28)
                    face(steel,-48,-118,-8,-83,0,-28)
                    face(Mint,-48,-118,-10,-91,0,-57)
                    face(silver,48,-118,16,-80,0,-28)
                    face(shine,48,-118,6,-83,0,-57)
                    face(silver,0,-133,-16,-101,0,-72,16,-101)
                    face(shine,0,-133,-16,-101,0,-100)
                    face(steel,0,-133,0,-100,16,-101)
                    face(Mint,0,-72,0,-100,16,-101)
                }
            }
            drawRect(Brush.horizontalGradient(0f to Navy, .34f to Navy.copy(.89f),
                .66f to Navy.copy(.12f), 1f to Color.Transparent))
        }
        Column(Modifier.align(Alignment.CenterStart).padding(17.dp), Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.v3_mark), "V3", Modifier.size(if (big) 46.dp else 30.dp))
                Heading(" Esports Manager", if (big) 31 else 17, Color.White)
            }
            Heading("V3", if (big) 71 else 40, Mint)
            for (game in Sport.entries) Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GameMark(game)
                Strong(game.title, color = Color.White)
                Small(game.genre, color = Color.LightGray)
            }
        }
    }
}
