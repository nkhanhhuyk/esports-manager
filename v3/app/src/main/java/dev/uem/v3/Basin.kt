package dev.uem.v3

import dev.uem.v3.Battlefield as Map

/** Six jungle nests, a red and a blue buff per side. River fauna share the
 * contested pit rotation with the larger objectives, never a third bonus pit. */
enum class Basin(val title:String,val pit:Int,val nests:IntArray,val art:Int,val notes:String) {
    ESTUARY("Estuary",Map.pit,Creature.forest.copyOf().apply { this[7]=Map.cell(21,16) },
        R.drawable.estuary,"Open crossings. Race for the northern brood or stack shoal blessings."),
    CALDERA("Glass Caldera",Map.cell(11,8),intArrayOf(Map.cell(7,13),Map.cell(5,7),Map.cell(9,8),Map.cell(5,11),
        Map.cell(12,16),Map.cell(10,18),Map.cell(17,17),Map.cell(19,15)),R.drawable.caldera,
        "Long rock walls divide the buffs. Cross the centre early or flank through reed beds."),
    SHOALS("Winter Shoals",Map.cell(13,9),intArrayOf(Map.cell(8,12),Map.cell(6,5),Map.cell(7,8),Map.cell(6,11),
        Map.cell(14,16),Map.cell(9,18),Map.cell(17,15),Map.cell(19,17)),R.drawable.shoals,
        "Narrow ice bridges. Approach the close pits from brush or use the outer lanes.");
    internal val island27 by lazy { Banks(this,true) }
    internal val riverlands by lazy { Banks(this,true,true,true) }
    internal val island by lazy { Banks(this,true,true) }
    internal val banks by lazy { Banks(this) }
    val grid get()=when(this) { ESTUARY->Map.tide; CALDERA->Map.caldera; SHOALS->Map.shoals }
    fun inhabitant(index:Int,cycle:Int):Creature {
        if (index%4==0) return Creature.buffs[(index/4+ordinal+cycle)%4]
        return Creature.packs[(index-index/4-1+ordinal*3+cycle)%10]
    }
    fun boss(side:Int,round:Int,variant:Int,seed:Int):Creature {
        if (side==0) return when(round) {
            0 -> Creature.minor[Math.floorMod(ordinal+variant,4)]
            1 -> if (this==ESTUARY) Creature.RAM else Creature.BELL
            else -> if (this==ESTUARY || (variant+round)%2==0) Creature.LEVIATHAN else Creature.HYDRA
        }
        return if (round%2==0 && this!=ESTUARY) Creature.river[Math.floorMod(variant+seed+round,4)]
            else Creature.major[Math.floorMod(seed+round+variant,4)]
    }
    companion object {
        fun from(f:Fixture)=entries[Math.floorMod(f.year-2027+f.week,3)]
    }
}
