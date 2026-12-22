package dev.uem.em.model

import kotlinx.serialization.Serializable

/** A one-time launch. Keep names and choices at the time of the win, even after a transfer. */
@Serializable
data class SignatureSkin(val player: Int, val handle: String, val target: String, val name: String)

@Serializable
data class ChampionshipLine(val team: Int, val designs: List<SignatureSkin>, val sold: Int,
    val revenue: Int, val fans: Int)
