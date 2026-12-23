package dev.uem.em.model

import kotlinx.serialization.Serializable

/** A one-time launch. Keep names and choices at the time of the win, even after a transfer. */
@Serializable
data class SignatureSkin(val player: Int, val handle: String, val target: String, val name: String)

@Serializable
data class ChampionshipLine(val team: Int, val designs: List<SignatureSkin>, val sold: Int,
    val revenue: Int, val fans: Int)

/**
 * A skin for the MVP of a world championship ([kind] "worlds") or of its final ("finals"): a category of its own beside
 * the champions' bundle, sold on its own by the club the player won it with. [sold] is 0 for championships decided before
 * the game had these skins.
 */
@Serializable
data class MvpSkin(val kind: String, val player: Int, val team: Int, val handle: String, val target: String, val name: String,
    val sold: Int = 0, val revenue: Int = 0, val fans: Int = 0)
