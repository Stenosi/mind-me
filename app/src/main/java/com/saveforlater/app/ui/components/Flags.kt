package com.saveforlater.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saveforlater.app.data.AppFlag
import com.saveforlater.app.ui.theme.Neo

private val FlagBlue = Color(0xFF1B3A8C)
private val FlagRed = Color(0xFFD8283C)
private val FlagWhite = Color.White

/**
 * Flat, simplified flag drawn in code (3:2) with the app's border, so every flag looks like part of
 * the interface. Details are reduced on purpose (fewer stripes and stars) to stay readable when small.
 */
@Composable
fun Flag(flag: AppFlag, modifier: Modifier = Modifier, width: Dp = 48.dp) {
    val c = Neo.colors
    val shape = RoundedCornerShape(width * 0.07f)
    Canvas(
        modifier
            .width(width)
            .aspectRatio(1.5f)
            .clip(shape)
            .border(c.borderWidth, c.border, shape),
    ) {
        when (flag) {
            AppFlag.UK -> drawUnitedKingdom()
            AppFlag.US -> drawUnitedStates()
            AppFlag.IT -> drawItaly()
        }
    }
}

private fun DrawScope.drawUnitedKingdom() {
    val w = size.width
    val h = size.height
    drawRect(FlagBlue)
    // White diagonals, then thinner red diagonals on top.
    val diagonalWhite = h * 0.22f
    val diagonalRed = h * 0.09f
    drawLine(FlagWhite, Offset(0f, 0f), Offset(w, h), strokeWidth = diagonalWhite)
    drawLine(FlagWhite, Offset(w, 0f), Offset(0f, h), strokeWidth = diagonalWhite)
    drawLine(FlagRed, Offset(0f, 0f), Offset(w, h), strokeWidth = diagonalRed)
    drawLine(FlagRed, Offset(w, 0f), Offset(0f, h), strokeWidth = diagonalRed)
    // White cross, then the narrower red cross.
    val crossWhite = h * 0.37f
    val crossRed = h * 0.23f
    drawRect(FlagWhite, Offset((w - crossWhite) / 2, 0f), Size(crossWhite, h))
    drawRect(FlagWhite, Offset(0f, (h - crossWhite) / 2), Size(w, crossWhite))
    drawRect(FlagRed, Offset((w - crossRed) / 2, 0f), Size(crossRed, h))
    drawRect(FlagRed, Offset(0f, (h - crossRed) / 2), Size(w, crossRed))
}

private fun DrawScope.drawUnitedStates() {
    val w = size.width
    val h = size.height
    drawRect(FlagWhite)
    // Seven stripes: red on 1st, 3rd, 5th, 7th.
    val stripe = h / 7f
    for (i in 0 until 7 step 2) drawRect(FlagRed, Offset(0f, i * stripe), Size(w, stripe + 0.5f))
    // Blue canton covering the top four stripes, with a simple grid of dots for the stars.
    val cantonW = w * 0.45f
    val cantonH = stripe * 4
    drawRect(FlagBlue, Offset(0f, 0f), Size(cantonW, cantonH))
    val dot = h * 0.03f
    val rows = 4
    for (row in 0 until rows) {
        val cols = if (row % 2 == 0) 4 else 3
        val xInset = if (row % 2 == 0) cantonW * 0.12f else cantonW * 0.24f
        val step = cantonW * 0.76f / 3f
        for (col in 0 until cols) {
            drawCircle(FlagWhite, dot, Offset(xInset + col * step, cantonH * (row + 0.7f) / (rows + 0.4f)))
        }
    }
}

private fun DrawScope.drawItaly() {
    val third = size.width / 3f
    drawRect(Color(0xFF009246), Offset(0f, 0f), Size(third + 0.5f, size.height))
    drawRect(FlagWhite, Offset(third, 0f), Size(third + 0.5f, size.height))
    drawRect(FlagRed, Offset(third * 2f, 0f), Size(third + 0.5f, size.height))
}
