package com.ptkdrake.valime.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.vector.PathParser
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The Valime mark as vector geometry, for the loaders that fill it: the two strokes of the V and
 * the star, with the play triangle cut out of the V where the strokes meet.
 *
 * Generated from the geometry in scripts/generate_brand_art.py (the design's 1024-unit canvas), so
 * the loader and the launcher icon are the same shape. Each stroke is a stadium with its round caps
 * as 24-segment polylines: under a third of a pixel off a true arc at the largest size the splash
 * draws it. One colour, so the star is part of the silhouette here rather than gold.
 */
private const val SilhouetteLeftStroke =
    "M551.7 692.5 L554.1 699.4 L555.5 706.6 L556.0 713.9 L555.5 721.2 L554.1 728.4 L551.8 735.3 L548.6 741.9 L544.5 748.0 L539.7 753.5 L534.2 758.4 L528.1 762.4 L521.5 765.7 L514.6 768.1 L507.4 769.5 L500.1 770.0 L492.8 769.5 L485.6 768.1 L478.7 765.8 L472.1 762.6 L466.0 758.5 L460.5 753.7 L455.6 748.2 L451.6 742.1 L448.3 735.5 L308.3 399.5 L305.9 392.6 L304.5 385.4 L304.0 378.1 L304.5 370.8 L305.9 363.6 L308.2 356.7 L311.4 350.1 L315.5 344.0 L320.3 338.5 L325.8 333.6 L331.9 329.6 L338.5 326.3 L345.4 323.9 L352.6 322.5 L359.9 322.0 L367.2 322.5 L374.4 323.9 L381.3 326.2 L387.9 329.4 L394.0 333.5 L399.5 338.3 L404.4 343.8 L408.4 349.9 L411.7 356.5Z"

private const val SilhouetteRightStroke =
    "M551.7 735.5 L548.4 742.1 L544.4 748.2 L539.5 753.7 L534.0 758.5 L527.9 762.6 L521.3 765.8 L514.4 768.1 L507.2 769.5 L499.9 770.0 L492.6 769.5 L485.4 768.1 L478.5 765.7 L471.9 762.4 L465.8 758.4 L460.3 753.5 L455.5 748.0 L451.4 741.9 L448.2 735.3 L445.9 728.4 L444.5 721.2 L444.0 713.9 L444.5 706.6 L445.9 699.4 L448.3 692.5 L588.3 356.5 L591.6 349.9 L595.6 343.8 L600.5 338.3 L606.0 333.5 L612.1 329.4 L618.7 326.2 L625.6 323.9 L632.8 322.5 L640.1 322.0 L647.4 322.5 L654.6 323.9 L661.5 326.3 L668.1 329.6 L674.2 333.6 L679.7 338.5 L684.5 344.0 L688.6 350.1 L691.8 356.7 L694.1 363.6 L695.5 370.8 L696.0 378.1 L695.5 385.4 L694.1 392.6 L691.7 399.5Z"

private const val SilhouetteStar =
    "M706.6 245.5 L713.9 279.3 L745.9 292.4 L716.0 309.8 L713.5 344.2 L687.7 321.2 L654.2 329.4 L668.1 297.8 L649.9 268.4 L684.3 271.9Z"

private const val SilhouettePlay =
    "M475.2 590.1 L475.2 681.9 L553.5 636.0Z"

/** The mark in design units, triangle already removed. Parsed once; nothing mutates it. */
private val silhouette: Path by lazy {
    fun parse(data: String) = PathParser().parsePathString(data).toPath()
    val strokes = Path().apply { op(parse(SilhouetteLeftStroke), parse(SilhouetteRightStroke), PathOperation.Union) }
    val mark = Path().apply { op(strokes, parse(SilhouetteStar), PathOperation.Union) }
    Path().apply { op(mark, parse(SilhouettePlay), PathOperation.Difference) }
}

private val silhouetteBounds: Rect by lazy { silhouette.getBounds() }

/**
 * Where the mark lands inside a canvas of [canvas] size: centred, aspect kept, filling
 * [fraction] of the shorter side. The 0.9 default matches the margin the old bitmaps carried.
 */
internal fun silhouetteFrame(canvas: Size, fraction: Float = 0.9f): Rect {
    val source = silhouetteBounds
    val scale = min(canvas.width, canvas.height) * fraction / max(source.width, source.height)
    val width = source.width * scale
    val height = source.height * scale
    val left = (canvas.width - width) / 2f
    val top = (canvas.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

/**
 * The mark rasterised once, opaque white on transparent, at exactly [canvas] pixels and placed at
 * [silhouetteFrame]. Tinted and used as an alpha source by the loader, so per frame there is no
 * path to fill and no clip to rasterise — only bitmap sampling.
 */
internal fun silhouetteMask(canvas: Size, fraction: Float = 0.9f): ImageBitmap {
    val width = canvas.width.roundToInt().coerceAtLeast(1)
    val height = canvas.height.roundToInt().coerceAtLeast(1)
    val bitmap = ImageBitmap(width, height)
    val frame = silhouetteFrame(Size(width.toFloat(), height.toFloat()), fraction)
    val source = silhouetteBounds
    val scale = frame.width / source.width
    Canvas(bitmap).apply {
        translate(frame.left, frame.top)
        scale(scale, scale)
        translate(-source.left, -source.top)
        drawPath(silhouette, Paint().apply { color = Color.White })
    }
    return bitmap
}
