package com.wisenhance.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Hand-rolled line icons so the UI keeps an SF-Symbols silhouette without
 * pulling in material-icons-extended (which would add ~30 MB unshrunk).
 */
object IosIcons {

    private fun build(name: String, block: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply(block).build()

    private fun ImageVector.Builder.line(
        width: Float = 1.9f,
        block: PathBuilder.() -> Unit,
    ) {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathFillType = PathFillType.NonZero,
            pathBuilder = block,
        )
    }

    private fun ImageVector.Builder.solid(block: PathBuilder.() -> Unit) {
        path(fill = SolidColor(Color.Black), pathBuilder = block)
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        close()
    }

    val Sparkle: ImageVector = build("Sparkle") {
        solid {
            moveTo(12f, 2f)
            curveTo(13.2f, 9.4f, 14.6f, 10.8f, 22f, 12f)
            curveTo(14.6f, 13.2f, 13.2f, 14.6f, 12f, 22f)
            curveTo(10.8f, 14.6f, 9.4f, 13.2f, 2f, 12f)
            curveTo(9.4f, 10.8f, 10.8f, 9.4f, 12f, 2f)
            close()
        }
    }

    val Photo: ImageVector = build("Photo") {
        line {
            moveTo(4f, 6.5f)
            lineTo(20f, 6.5f)
            lineTo(20f, 17.5f)
            lineTo(4f, 17.5f)
            close()
            moveTo(4.2f, 16.4f)
            lineTo(9f, 11.4f)
            lineTo(12.2f, 14.6f)
            lineTo(14.8f, 12f)
            lineTo(19.8f, 17.2f)
        }
        solid { circle(8.6f, 10f, 1.35f) }
    }

    val Sliders: ImageVector = build("Sliders") {
        line {
            moveTo(3.5f, 8f)
            lineTo(20.5f, 8f)
            moveTo(3.5f, 16f)
            lineTo(20.5f, 16f)
        }
        solid {
            circle(9f, 8f, 2.4f)
            circle(15f, 16f, 2.4f)
        }
    }

    val ChevronRight: ImageVector = build("ChevronRight") {
        line(2f) {
            moveTo(9f, 5f)
            lineTo(16f, 12f)
            lineTo(9f, 19f)
        }
    }

    val ChevronDown: ImageVector = build("ChevronDown") {
        line(2f) {
            moveTo(6f, 9f)
            lineTo(12f, 15f)
            lineTo(18f, 9f)
        }
    }

    val Check: ImageVector = build("Check") {
        line(2.1f) {
            moveTo(5f, 12.5f)
            lineTo(9.5f, 17f)
            lineTo(19f, 7f)
        }
    }

    val Xmark: ImageVector = build("Xmark") {
        line(2f) {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Zoom: ImageVector = build("Zoom") {
        line {
            moveTo(11f, 4f)
            curveTo(7.13f, 4f, 4f, 7.13f, 4f, 11f)
            curveTo(4f, 14.87f, 7.13f, 18f, 11f, 18f)
            curveTo(14.87f, 18f, 18f, 14.87f, 18f, 11f)
            curveTo(18f, 7.13f, 14.87f, 4f, 11f, 4f)
            close()
            moveTo(15.4f, 15.4f)
            lineTo(20f, 20f)
            moveTo(8.2f, 11f)
            lineTo(13.8f, 11f)
            moveTo(11f, 8.2f)
            lineTo(11f, 13.8f)
        }
    }

    val Save: ImageVector = build("Save") {
        line {
            moveTo(12f, 3f)
            lineTo(12f, 15f)
            moveTo(7.5f, 10.5f)
            lineTo(12f, 15f)
            lineTo(16.5f, 10.5f)
            moveTo(4.5f, 20f)
            lineTo(19.5f, 20f)
        }
    }

    val Share: ImageVector = build("Share") {
        line {
            moveTo(12f, 15.5f)
            lineTo(12f, 3f)
            moveTo(8f, 7f)
            lineTo(12f, 3f)
            lineTo(16f, 7f)
            moveTo(5.5f, 12f)
            lineTo(5.5f, 20.5f)
            lineTo(18.5f, 20.5f)
            lineTo(18.5f, 12f)
        }
    }

    val Cloud: ImageVector = build("Cloud") {
        line {
            moveTo(7f, 19f)
            curveTo(4.2f, 19f, 3f, 16.9f, 3f, 14.7f)
            curveTo(3f, 12.5f, 4.5f, 10.7f, 6.5f, 10.3f)
            curveTo(7.1f, 7.6f, 9.3f, 5.6f, 12f, 5.6f)
            curveTo(15.2f, 5.6f, 17.8f, 8.2f, 17.8f, 11.4f)
            curveTo(19.7f, 11.7f, 21f, 13.4f, 21f, 15.3f)
            curveTo(21f, 17.4f, 19.3f, 19f, 17.2f, 19f)
            lineTo(7f, 19f)
            close()
        }
    }

    val Bolt: ImageVector = build("Bolt") {
        solid {
            moveTo(13.5f, 2f)
            lineTo(4f, 14f)
            lineTo(10.8f, 14f)
            lineTo(9.8f, 22f)
            lineTo(20f, 9f)
            lineTo(13.2f, 9f)
            close()
        }
    }

    val Key: ImageVector = build("Key") {
        line {
            moveTo(5f, 15.5f)
            arcTo(3.6f, 3.6f, 0f, true, true, 12.2f, 15.5f)
            arcTo(3.6f, 3.6f, 0f, true, true, 5f, 15.5f)
            close()
            moveTo(11.6f, 13.4f)
            lineTo(20.5f, 4.5f)
            moveTo(17.4f, 7.6f)
            lineTo(19.9f, 10.1f)
        }
    }

    val Info: ImageVector = build("Info") {
        line {
            moveTo(21f, 12f)
            arcTo(9f, 9f, 0f, true, true, 3f, 12f)
            arcTo(9f, 9f, 0f, true, true, 21f, 12f)
            moveTo(12f, 11f)
            lineTo(12f, 16.5f)
        }
        solid { circle(12f, 7.9f, 1.1f) }
    }

    val Reset: ImageVector = build("Reset") {
        line {
            moveTo(19.5f, 12f)
            arcTo(7.5f, 7.5f, 0f, true, true, 4.5f, 12f)
            moveTo(1.6f, 12f)
            lineTo(4.6f, 9f)
            lineTo(7.6f, 12f)
        }
    }

    val Trash: ImageVector = build("Trash") {
        line {
            moveTo(4.5f, 6.5f)
            lineTo(19.5f, 6.5f)
            moveTo(9f, 6.5f)
            lineTo(9f, 4f)
            lineTo(15f, 4f)
            lineTo(15f, 6.5f)
            moveTo(6.5f, 6.5f)
            lineTo(7.4f, 20f)
            lineTo(16.6f, 20f)
            lineTo(17.5f, 6.5f)
        }
    }
}
