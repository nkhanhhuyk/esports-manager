package dev.uem.em.ui

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import dev.uem.em.model.World

internal fun widget(w: World, id: String) = "hide/$id" !in w.dashboard

private val widgets = linkedMapOf("figures" to "Overview", "guide" to "Tips", "impact" to "Patch impact",
    "upcoming" to "Upcoming games", "road" to "Qualification", "board" to "Board",
    "messages" to "Inbox", "headlines" to "News", "followed" to "Followed teams")

internal val favouritePages = linkedMapOf(
    "Calendar" to Screen.Schedule, "Competitions" to Screen.Comps, "Statistics" to Screen.Stats,
    "Players" to Screen.Players, "Teams" to Screen.Teams, "Staff" to Screen.StaffDir,
    "Transfer history" to Screen.Transfers, "Career centre" to Screen.Centre,
    "Global search" to Screen.Search, "Social media" to Screen.Social,
    "History" to Screen.History, "Region standings" to Screen.Regions,
    "Solo queue" to Screen.SoloQ, "Rankings" to Screen.Rankings, "Tier lists" to Screen.Tiers,
    "Compare" to Screen.CompareHub, "Settings" to Screen.Settings
)

@Composable
internal fun DashboardPanel(vm: GameVm, w: World) {
    var edit by rememberSaveable { mutableStateOf(false) }
    fun toggle(key: String) {
        w.dashboard = if (key in w.dashboard) w.dashboard-key else w.dashboard+key
        vm.edit()
    }
    Card("My dashboard") {
        for (pin in w.dashboard) favouritePages[pin]?.let { page -> CardLink(pin) { vm.go(page) } }
        Pill(if (edit) "Done" else "Customise") { edit = !edit }
        if (edit) {
            Muted("Widgets")
            for ((id,label) in widgets) if (w.userOrg>=0 || id=="figures" || id=="guide")
                KV(label) { Pill(if (widget(w,id)) "Shown" else "Hidden") { toggle("hide/$id") } }
            Muted("Favourite pages appear in the order you pin them.")
            for (name in favouritePages.keys) KV(name) {
                Pill(if (name in w.dashboard) "Unpin" else "Pin") { toggle(name) }
            }
            Pill("Restore defaults") { w.dashboard = emptyList(); vm.edit() }
        }
    }
}
