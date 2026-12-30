package dev.uem.v3

import kotlinx.serialization.json.*
import kotlin.math.roundToInt

/** A read-only, one-chapter camera feed. Never built in Calendar or during a headless match. */
internal object StudioFeed {
    private fun row(vararg items:Any) = buildJsonArray {
        for (x in items) when(x) {
            is Number -> add(x)
            is Boolean -> add(x)
            is JsonElement -> add(x)
            else -> add(x.toString())
        }
    }
    private fun Iterable<Int>.nums()=JsonArray(map { JsonPrimitive(it) })
    fun scene(s:Scene, players:List<Player>):String {
        val initial=requireNotNull(s.frames.first().field)
        val tide=initial.district==null
        val grid=initial.terrain
        val grids=s.frames.map { it.field!!.terrain }.distinct()
        // Deduplicate sight footprints. Only a change of ward, terrain or
        // day/night radius needs another visibility query during export.
        val footprints=linkedMapOf<Triple<Int,Int,Int>,Int>()
        return buildJsonObject {
            put("width",grid.cols)
            put("height",grid.rows)
            put("time",s.time)
            put("chapter",s.index)
            put("tide",tide)
            put("venue",initial.district?.title ?: initial.basin.title)
            put("sites",initial.sites?.asList()?.nums() ?: JsonArray((if(initial.expanded) Island.roads else if(initial.extended) Island27.roads else Reach.roads).map { it.asList().nums() }))
            put("maps",JsonArray(grids.map { g -> JsonPrimitive(CharArray(g.cols*g.rows) { g.tile(it) }.concatToString()) }))
            put("cast",JsonArray(initial.draft.mapIndexed { i,id ->
                if (tide) Cast.heroes[id].let { row(id,it.kit.name,it.school.name,players[i].handle,it.reach) }
                else Cast.operatives[id].let { row(id,it.name,it.corps.name,players[i].handle,0) }
            }))
            put("events",JsonArray(s.casts.map {
                row(it.tick,it.from,it.to,it.type.name,it.amount,it.absorbed,it.origin,it.impact,it.ultimate,it.name,
                    it.shotLabel,it.volley?.rounds ?: 0,it.volley?.hits ?: 0,it.volley?.heads ?: 0,it.lethal,it.volley?.lastZone?.name ?: "")
            }))
            put("frames",JsonArray(s.frames.mapIndexed { k,f ->
                val field=f.field!!
                val state=field.tideState
                buildJsonObject {
                    put("map",grids.indexOf(field.terrain))
                    put("score",row(f.left,f.right))
                    put("vision",field.vision.nums())
                    put("call",field.call)
                    put("night",state?.night==true)
                    put("river",state?.river?.name.orEmpty())
                    put("wards",state?.wards?.nums() ?: JsonArray(emptyList()))
                    if(state!=null) {
                        put("swept",state.spotted)
                        put("life",state.expiresIn.nums())
                        put("eyes",state.wards.mapIndexed { i,n ->
                            if(n<0 || state.spotted and (1 shl i)!=0) -1 else
                                footprints.getOrPut(Triple(grids.indexOf(field.terrain),n,state.wardRange)) { footprints.size }
                        }.nums())
                    }
                    put("warnings",JsonArray(state?.warnings.orEmpty().map { w ->
                        val cells=field.terrain.cells.filter {
                            w.pattern.hits(grid.d2(w.cell,it)) && field.terrain.clear(w.cell,it)
                        }
                        row(w.cell,w.pattern.name,w.left,cells.nums())
                    }))
                    if(!tide) put("bomb",s.bombStatus(f).name)
                    put("relay",row(f.carrier,field.dropped,field.pad,f.fuse,field.ready,field.cutting,f.cut))
                    put("u",JsonArray(f.units.mapIndexed { i,u ->
                        row(u.x,u.y,u.hp,u.maxHp,u.shield,u.stun,u.reload,u.gun.ordinal,
                            (Bearing.yaw(s,k,i)*1000).roundToInt(),u.focus,field.angles.getOrNull(i) ?: -1,
                            field.visionRadius.getOrNull(i) ?: if(u.gun==Gun.SURVEY) 289 else 121,
                            if(tide) "" else f.weaponLabel(i),u.resource)
                    }))
                    put("p",JsonArray(field.pieces.mapIndexedNotNull { i,p ->
                        if(p.hp<=0 && p.kind!=Piece.LEVIATHAN && p.kind!=Piece.CAMP) null else
                            row(i,p.kind.ordinal,p.side,p.cell,p.hp,p.max,p.members.nums(),p.creature?.title.orEmpty(),p.readyIn,p.lane,p.creature?.buff==true,p.creature?.let { it==Creature.EMBER || it==Creature.BRIAR }==true)
                    }))
                    put("shots",JsonArray(field.attacks.map { row(it.from,it.to,it.side,it.melee,it.target,it.damage,it.attacker,it.wave,it.member,it.lastHit,it.firingMember) }))
                    put("smoke",field.clouds.nums())
                    put("walls",JsonArray(field.cover.map { row(it.cell,it.facing,it.life,it.max,it.owner,it.carried) }))
                    put("zones",JsonArray(field.zones.map { row(it.cell,it.fire,it.owner) }))
                }
            }))
            if(tide) put("sight",JsonArray(footprints.keys.map { (map,n,radius) ->
                val g=grids[map]
                g.cells.filter { g.clearDistance2(n,it)<=radius }.nums()
            }))
        }.toString()
    }
}
