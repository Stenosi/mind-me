package com.saveforlater.app.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import com.saveforlater.app.data.ItemEntity
import com.saveforlater.app.ui.subtitle
import com.saveforlater.app.ui.theme.NeoPalette
import com.saveforlater.app.util.placeholderInitial
import java.io.File
import kotlin.math.max

private const val INK = 0xFF111111.toInt()

/** The frame around pictures in the dark theme, the same grey as the app's borders there. */
private const val DARK_LINE = 0xFF454952.toInt()

/** Widgets are drawn by the home screen, which only takes plain pictures: the app draws them here. */

/** A collection's icon in one colour, filling a square of [sizePx]. */
internal fun iconPicture(icon: ImageVector, color: Int, sizePx: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(sizePx / icon.viewportWidth, sizePx / icon.viewportHeight)
    draw(canvas, icon.root, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
    return bitmap
}

/** Draws a vector icon, moving and scaling its groups as they ask (some icons are drawn off to one side and shifted back). */
private fun draw(canvas: Canvas, node: VectorNode, paint: Paint) {
    when (node) {
        is VectorGroup -> {
            canvas.save()
            canvas.translate(node.translationX + node.pivotX, node.translationY + node.pivotY)
            canvas.rotate(node.rotation)
            canvas.scale(node.scaleX, node.scaleY)
            canvas.translate(-node.pivotX, -node.pivotY)
            node.forEach { draw(canvas, it, paint) }
            canvas.restore()
        }
        is VectorPath -> {
            val path = PathParser().addPathNodes(node.pathData).toPath().asAndroidPath()
            if (node.pathFillType == PathFillType.EvenOdd) path.fillType = Path.FillType.EVEN_ODD
            canvas.drawPath(path, paint)
        }
    }
}

/** The saved preview of a save, cut to [width] x [height]; without one, the accent colour and the first letter. */
internal fun itemPicture(item: ItemEntity, width: Int, height: Int, dark: Boolean): Bitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val preview = item.thumbnailLocal?.let { decode(File(it), max(width, height)) }
    val stroke = max(2f, minOf(width, height) * if (dark) 0.015f else 0.035f)
    val radius = minOf(width, height) * 0.13f
    val box = RectF(stroke / 2, stroke / 2, width - stroke / 2, height - stroke / 2)
    val shape = Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) }
    canvas.save()
    canvas.clipPath(shape)
    canvas.drawColor(NeoPalette.Yellow.toArgb())
    if (preview != null) {
        // Fill the box and cut what sticks out.
        val scale = max(width.toFloat() / preview.width, height.toFloat() / preview.height)
        val w = preview.width * scale
        val h = preview.height * scale
        canvas.drawBitmap(preview, null, RectF((width - w) / 2, (height - h) / 2, (width + w) / 2, (height + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
    } else {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK
            textSize = height * 0.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
        val letter = placeholderInitial(item.title, item.url, item.subtitle())
        canvas.drawText(letter, width / 2f, height / 2f - (paint.ascent() + paint.descent()) / 2, paint)
    }
    canvas.restore()
    canvas.drawPath(shape, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (dark) DARK_LINE else INK; style = Paint.Style.STROKE; strokeWidth = stroke })
    return bitmap
}

private fun decode(file: File, wanted: Int): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= wanted) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()
