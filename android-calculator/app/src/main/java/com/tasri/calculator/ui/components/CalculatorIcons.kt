package com.tasri.calculator.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * The only icons the calculator uses, as 24dp [ImageVector]s.
 *
 * Replaces `androidx.compose.material:material-icons-extended` (thousands of icon classes) with seven small,
 * lazily built vectors. Path data is the standard Material Icons geometry (Rounded for History, MoreVert,
 * UnfoldLess, UnfoldMore, SwapVert, and Close; Outlined for Backspace). Fills are opaque black: the `Icon`
 * composable tints them with its `tint` / `LocalContentColor`, exactly like the library icons.
 */
object CalculatorIcons {

    /** Mirrors automatically in right-to-left layouts (the point of the tag always faces the text start). */
    val Backspace: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.Backspace",
            autoMirror = true,
            pathData = "M22 3H7c-.69 0-1.23.35-1.59.88L0 12l5.41 8.11c.36.53.9.89 1.59.89h15c1.1 0 2-.9 2-2V5" +
                "c0-1.1-.9-2-2-2zm0 16H7.07L2.4 12l4.66-7H22v14zm-11.59-2L14 13.41 17.59 17 19 15.59 15.41 12" +
                " 19 8.41 17.59 7 14 10.59 10.41 7 9 8.41 12.59 12 9 15.59z"
        )
    }

    val History: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.History",
            pathData = "M13.26 3C8.17 2.86 4 6.95 4 12H2.21c-.45 0-.67.54-.35.85l2.79 2.8c.2.2.51.2.71 0l2.79-2.8" +
                "c.31-.31.09-.85-.36-.85H6c0-3.9 3.18-7.05 7.1-7 3.72.05 6.85 3.18 6.9 6.9.05 3.91-3.1 7.1-7 7.1" +
                "-1.61 0-3.1-.55-4.28-1.48-.4-.31-.96-.28-1.32.08-.42.42-.39 1.13.08 1.49C9 20.29 10.91 21 13 21" +
                "c5.05 0 9.14-4.17 9-9.26-.13-4.69-4.05-8.61-8.74-8.74zm-.51 5c-.41 0-.75.34-.75.75v3.68" +
                "c0 .35.19.68.49.86l3.12 1.85c.36.21.82.09 1.03-.26.21-.36.09-.82-.26-1.03l-2.88-1.71v-3.4" +
                "c0-.4-.34-.74-.75-.74z"
        )
    }

    val MoreVert: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.MoreVert",
            pathData = "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2" +
                "-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"
        )
    }

    /** Two chevrons pointing at each other: "collapse the scientific keys". */
    val UnfoldLess: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.UnfoldLess",
            pathData = "M8.12 19.3c.39.39 1.02.39 1.41 0L12 16.83l2.47 2.47c.39.39 1.02.39 1.41 0 .39-.39.39-1.02 0" +
                "-1.41l-3.17-3.17c-.39-.39-1.02-.39-1.41 0l-3.17 3.17c-.4.38-.4 1.02-.01 1.41zm7.76-14.6" +
                "c-.39-.39-1.02-.39-1.41 0L12 7.17 9.53 4.7c-.39-.39-1.02-.39-1.41 0-.39.39-.39 1.02 0 1.41" +
                "l3.17 3.17c.39.39 1.02.39 1.41 0l3.17-3.17c.4-.39.4-1.03.01-1.41z"
        )
    }

    /** Two chevrons pointing away from each other: "expand the scientific keys". */
    val UnfoldMore: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.UnfoldMore",
            pathData = "M12 5.83l2.46 2.46c.39.39 1.02.39 1.41 0 .39-.39.39-1.02 0-1.41L12.7 3.7" +
                "c-.39-.39-1.02-.39-1.41 0L8.12 6.88c-.39.39-.39 1.02 0 1.41.39.39 1.02.39 1.41 0L12 5.83z" +
                "m0 12.34l-2.46-2.46c-.39-.39-1.02-.39-1.41 0-.39.39-.39 1.02 0 1.41l3.17 3.18" +
                "c.39.39 1.02.39 1.41 0l3.17-3.17c.39-.39.39-1.02 0-1.41-.39-.39-1.02-.39-1.41 0L12 18.17z"
        )
    }

    /** Vertical swap arrows for the unit converter. */
    val SwapVert: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.SwapVert",
            pathData = "M16 17.01V10h-2v7.01h-3L15 21l4-3.99h-3zM9 3L5 6.99h3V14h2V6.99h3L9 3z"
        )
    }

    /** Clean X close icon for dismissing full-screen overlays. */
    val Close: ImageVector by lazy {
        icon(
            name = "CalculatorIcons.Close",
            pathData = "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"
        )
    }

    private fun icon(name: String, pathData: String, autoMirror: Boolean = false): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror
        )
            .addPath(
                pathData = PathParser().parsePathString(pathData).toNodes(),
                fill = SolidColor(Color.Black)
            )
            .build()
}
