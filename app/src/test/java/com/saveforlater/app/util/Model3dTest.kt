package com.saveforlater.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Model3dTest {
    @Test fun theViewerTakesTheFormatsItKnowsWhateverTheCase() {
        for (type in listOf("glb", "gltf", "stl", "obj", "fbx", "bbmodel")) {
            assertEquals(type, viewableModelType("/data/items/1/My model.${type.uppercase()}"))
        }
    }

    @Test fun otherFilesAreLeftAlone() {
        for (path in listOf("scene.blend", "chair.usdz", "photo.png", "noextension", "/folder.glb/readme", null)) assertNull(viewableModelType(path))
    }
}
