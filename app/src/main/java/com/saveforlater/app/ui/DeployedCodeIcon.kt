package com.saveforlater.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp

/**
 * "Deployed code" (an outlined cube) from Google's Material Symbols, Apache License 2.0. It is not in
 * the Material Icons Extended package, so the official outlined path is embedded here. The source SVG
 * uses a viewBox starting at y = -960, hence the vertical shift.
 */
val DeployedCodeIcon: ImageVector by lazy {
    val data = "M440-183v-274L200-596v274l240 139Zm80 0 240-139v-274L520-457v274Zm-40-343 237-137-237-137-237 137 237 137ZM160-252q-19-11-29.5-29T120-321v-318q0-22 10.5-40t29.5-29l280-161q19-11 40-11t40 11l280 161q19 11 29.5 29t10.5 40v318q0 22-10.5 40T800-252L520-91q-19 11-40 11t-40-11L160-252Zm320-228Z"
    ImageVector.Builder(
        name = "DeployedCode",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 960f,
        viewportHeight = 960f,
    ).apply {
        group(translationY = 960f) {
            addPath(PathParser().parsePathString(data).toNodes(), fill = SolidColor(Color.Black))
        }
    }.build()
}
