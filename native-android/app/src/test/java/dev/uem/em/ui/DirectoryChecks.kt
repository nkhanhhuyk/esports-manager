package dev.uem.em.ui

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithText

/** Compose can become idle while the directory worker is still reading the world. */
internal fun ComposeTestRule.awaitDirectoryData(screen: Screen) {
    val label = when (screen) {
        Screen.Players -> "tick two to compare"
        Screen.Transfers -> "between clubs"
        Screen.CompareHub -> "Choose two."
        else -> return
    }
    waitUntil(30_000) {
        onAllNodesWithText(label, substring = true, ignoreCase = true).fetchSemanticsNodes().isNotEmpty()
    }
    waitForIdle()
}
