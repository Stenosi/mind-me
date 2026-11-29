package com.saveforlater.app.util

/** The 3D formats the app's viewer can show (see assets/viewer). Others keep their icon and open elsewhere. */
private val VIEWABLE_MODELS = setOf("glb", "gltf", "stl", "obj", "fbx", "bbmodel")

/** Above this size the preview picture is not made by itself: the model is loaded only when the user opens it. */
const val MODEL_AUTO_PREVIEW_MAX_BYTES = 30L * 1024 * 1024

/** The viewer's name for the format of the file at [path], or null when it cannot show it. */
fun viewableModelType(path: String?): String? =
    path?.substringAfterLast('/')?.substringAfterLast('.', "")?.lowercase()?.takeIf { it in VIEWABLE_MODELS }
