package dev.uem.em.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoPacked

/**
 * What lineup synergy is measured against in one game (see sim.Composites.refresh), worked out on the first of every
 * month: the composite skills players of each lineup position usually have, and the league lineups' average synergy.
 */
@Serializable
class SynergyRef(
    val titleId: String,
    /** The day it was worked out. */
    var day: Int = 0,
    /** The league lineups' average synergy score. */
    var avg: Double = 0.0,
    /** Position peers' mean composite skills, lineup position by position (each a row of the game's skills). */
    @ProtoPacked var peers: DoubleArray = DoubleArray(0),
    /** Per skill, how far the best player of a league lineup usually stands out at it (since 24 Dec 2026; empty in older saves until the next day). */
    @ProtoPacked var lead: DoubleArray = DoubleArray(0),
)
