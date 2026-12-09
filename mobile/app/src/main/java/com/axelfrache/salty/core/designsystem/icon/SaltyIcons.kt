package com.axelfrache.salty.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Line icons from the mockups (24x24, 2px stroke). Tinted by Icon(). */
object SaltyIcons {
    val Home by lazy { icon("Home", "M4 10.5 12 4l8 6.5V20H4Z", "M10 20v-5h4v5") }
    val Discover by lazy { icon("Discover", circle(12f, 12f, 9f), "M15.5 8.5l-2 5-5 2 2-5Z") }
    val Add by lazy { icon("Add", circle(12f, 12f, 9f), "M12 8v8M8 12h8") }
    val Match by lazy {
        icon(
            "Match", circle(9f, 8f, 3.5f), "M2.5 20a6.5 6.5 0 0 1 13 0",
            circle(16.5f, 8f, 3f), "M17 14a5.5 5.5 0 0 1 4.5 6",
        )
    }
    val Eye by lazy { icon("Eye", "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z", circle(12f, 12f, 3f)) }
    val EyeOff by lazy {
        icon(
            "EyeOff",
            "M17.9 17.9A10.1 10.1 0 0 1 12 19C5.5 19 2 12 2 12a18 18 0 0 1 5.1-5.9M9.9 5.2A9.7 9.7 0 0 1 12 5c6.5 0 10 7 10 7a18 18 0 0 1-2.2 3.2",
            "M14.1 14.1a3 3 0 1 1-4.2-4.2",
            "M2 2l20 20",
        )
    }
    val Profile by lazy { icon("Profile", circle(12f, 8f, 4f), "M4 21a8 8 0 0 1 16 0") }
    val Search by lazy { icon("Search", circle(11f, 11f, 7f), "M20 20l-4-4") }
    val Close by lazy { icon("Close", "M6 6l12 12M18 6 6 18") }
    val ChevronDown by lazy { icon("ChevronDown", "M6 9l6 6 6-6") }
}

private fun circle(cx: Float, cy: Float, r: Float) =
    "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0Z"

private fun icon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach {
            addPath(
                pathData = addPathNodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()
