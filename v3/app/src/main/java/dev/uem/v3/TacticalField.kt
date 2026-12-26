package dev.uem.v3

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*

/** Original tactical diagrams. Only event identity, zone and sequence come from the resolver. */
@Composable
fun TacticalField(m: Match, cursor: Int) {
    val tide = m.score.fixture.game == Sport.TIDE
    val b = m.beats[cursor]
    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / 336, size.height / 200, Offset.Zero) {
            fun tile(x: Int, y: Int, w: Int, h: Int, c: Color) = drawRect(c,
                Offset(x.toFloat(), y.toFloat()), Size(w.toFloat(), h.toFloat()))
            fun line(a: Int, d: Int, x: Int, y: Int, c: Color, width: Float) =
                drawLine(c, Offset(a.toFloat(), d.toFloat()), Offset(x.toFloat(), y.toFloat()), width)
            fun side(i: Int) = if (i == 0) Mint else Coral
            if (tide) {
                tile(0, 0, 336, 200, Color(0xff143637))
                repeat(21) { x ->
                    repeat(13) { y ->
                        val i = (x * 19 + y * 7 + x * y * 5) % 11
                        val px = x * 16 + i / 2
                        val py = y * 16
                        if (i < 8) {
                            tile(px, py, 14, 16, Color(0xff0b292c))
                            tile(px+2, py-2, 10, 13, Color(0xff206049))
                            tile(px+4, py-4, 6, 6, Color(0xff388264))
                        } else tile(px, py, 5, 4, Color(0xff32614f))
                    }
                }
                line(37,-13,292,213,Color(0xff186084),31f)
                line(37,-13,292,213,Color(0xff2690a0),18f)
                for (width in listOf(19f, 13f)) {
                    val path = if (width > 15) Color(0xff39544b) else Color(0xff988665)
                    line(28,169,28,35,path,width)
                    line(28,35,308,35,path,width)
                    line(28,169,308,35,path,width)
                    line(28,169,308,169,path,width)
                    line(308,169,308,35,path,width)
                }
                tile(143,83,51,34,Color(0xff635142))
                repeat(7) { tile(145+it*7,85,5,30,Color(0xffbda072)) }
                drawCircle(Color(0xff65eeff), 13f, Offset(122f, 105f), style = Stroke(3f))
                for (team in 0..1) {
                    val x = if (team == 0) 28 else 308
                    val y = if (team == 0) 169 else 35
                    tile(x-15,y-15,30,30,Navy)
                    tile(x-10,y-10,20,20,side(team))
                    tile(x-6,y-6,12,12,Navy)
                    val towers = listOf(28 to 113, 28 to 61, 86 to 141, 127 to 122, 117 to 169, 203 to 169)
                    towers.forEachIndexed { i, (tx, ty) ->
                        val towerX = if (team == 0) tx else 336-tx
                        val towerY = if (team == 0) ty else 204-ty
                        val lane = if (team == 0) i / 2 else 2 - i / 2
                        val lost = (0..cursor).count { j ->
                            val e = m.beats[j]
                            e.zone == lane && e.actor / 6 != team && e.action == Action.TOWER
                        }
                        tile(towerX-7, towerY-6, 14, 14, Navy)
                        if (lost <= 1 - i % 2) {
                            tile(towerX-5, towerY-8, 10, 13, side(team))
                            tile(towerX-3, towerY-6, 6, 6, Color.White)
                        }
                    }
                }
            } else {
                tile(0,0,336,200,Color(0xff494955))
                repeat(22) { tile(it*16,0,1,200,Color(0xff54545d)) }
                repeat(13) { tile(0,it*16,336,1,Color(0xff54545d)) }
                fun wall(x: Int,y: Int,w: Int,h: Int) {
                    tile(x+4,y+6,w,h,Color(0xff202536))
                    tile(x,y,w,h,Color(0xffa49279))
                    tile(x+3,y+3,w-6,h-6,Color(0xff736859))
                }
                for (j in 0..1) {
                    val l = if (j == 0) 70 else 220
                    val t = if (j == 0) 39 else 118
                    tile(l,t,51,43,Color(0xff83613c))
                    tile(l+3,t+3,45,37,Color(0xff503f37))
                    repeat(6) { tile(l+it*8,t+40,4,3,Color(0xffffb951)) }
                    wall(l-27,t+8,15,35)
                    wall(l+60,t-24,15,42)
                    wall(l+25,t-14,20,13)
                    wall(l+7,t+29,14,11)
                }
                wall(0,86,60,22); wall(276,86,60,22); wall(86,94,72,24)
                wall(165,0,29,69); wall(166,135,25,65); wall(207,64,42,18)
                wall(51,133,55,36); wall(248,8,59,24)
                for (i in 0..5) tile(169,84+i*5,24,3,Color(0xffd4bb89))
            }
            val focus = if (tide) listOf(92 to 35,168 to 100,244 to 169,122 to 105)[b.zone]
                else if (b.zone == 0) 96 to 59 else 246 to 138
            val (x,y) = focus
            drawCircle(Color(0x65fff4b2), 22f, Offset(x.toFloat(),y.toFloat()))
            drawCircle(Color(0xfff8d580), 22f, Offset(x.toFloat(),y.toFloat()), style = Stroke(1.6f))
            fun unit(px: Int, py: Int, team: Int, active: Boolean) {
                val colour = side(team)
                tile(px-7,py+5,14,4,Navy.copy(.7f))
                tile(px-6,py-7,12,14,Navy)
                tile(px-5,py-6,10,6,colour)
                tile(px-4,py,8,4,colour)
                tile(px-4,py-3,8,2,Navy)
                tile(px-1,py-3,4,1,Color.White)
                tile(px-4,py+5,3,2,colour); tile(px+1,py+5,3,2,colour)
                if (active) tile(px-6,py-11,12,2,Color.White)
            }
            val actor = b.actor / 6
            for (i in 0..11) {
                if (i == b.actor || i == b.victim || i == b.help) continue
                if (!tide && (0..cursor).any { j -> m.beats[j].round == b.round && m.beats[j].victim == i }) continue
                val s = i / 6
                val (px,py) = if (tide) listOf(49 to 36,91 to 81,138 to 117,179 to 169,151 to 169,114 to 135)[i%6]
                    else listOf(67 to 124,133 to 149,111 to 183,34 to 64,128 to 73,30 to 146)[i%6]
                val flip = if (tide) s == 1 else s != (if (b.round <= 24) (b.round-1)/12 else b.round%2)
                val dx = if (flip) 336-px else px
                val dy = if (flip) 200-py else py
                if (kotlin.math.abs(dx-x) > 26 || kotlin.math.abs(dy-y) > 20) unit(dx,dy,s,false)
            }
            val sign = if (actor == 0) 1 else -1
            if (b.help >= 0) unit(x-24*sign, y+12, actor, false)
            if (b.victim >= 0) {
                line(x,y,x+16*sign,y-4,Color(0xffffd883),3f)
                unit(x+16*sign,y-4,1-actor,false)
            }
            unit(x-5*sign,y,actor,true)
        }
    }
}
