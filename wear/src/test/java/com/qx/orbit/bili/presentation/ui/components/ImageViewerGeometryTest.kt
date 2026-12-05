package com.qx.orbit.bili.presentation.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class ImageViewerGeometryTest {

    @Test
    fun fittedSizeMaintainsAspectRatioWideImage() {
        val viewport = IntSize(400, 400)
        val image = IntSize(1920, 1080)
        val fitted = calculateFittedImageSize(viewport, image)
        assertEquals(400f, fitted.width, 0.01f)
        assertEquals(400f * (1080f / 1920f), fitted.height, 0.01f)
    }

    @Test
    fun fittedSizeMaintainsAspectRatioTallImage() {
        val viewport = IntSize(400, 400)
        val image = IntSize(1080, 1920)
        val fitted = calculateFittedImageSize(viewport, image)
        assertEquals(400f * (1080f / 1920f), fitted.width, 0.01f)
        assertEquals(400f, fitted.height, 0.01f)
    }

    @Test
    fun fittedSizeHandlesEmptyOrZeroDimensions() {
        val fitted = calculateFittedImageSize(IntSize(0, 0), IntSize(100, 100))
        assertEquals(0f, fitted.width, 0.01f)
        assertEquals(0f, fitted.height, 0.01f)
    }

    @Test
    fun roundScreenScaleFitsDiagonalInsideDiameter() {
        val viewport = IntSize(400, 400)
        val image = IntSize(400, 400)
        val fitted = calculateFittedImageSize(viewport, image)
        val scale = calculateInitialRoundScale(isRoundScreen = true, viewportSize = viewport, fittedSize = fitted)
        val expectedScale = 400f / hypot(400f, 400f)
        assertEquals(expectedScale, scale, 0.01f)
        assertTrue(scale < 1.0f)
    }

    @Test
    fun squareScreenDoesNotApplyDiagonalScale() {
        val viewport = IntSize(400, 400)
        val image = IntSize(400, 400)
        val fitted = calculateFittedImageSize(viewport, image)
        val scale = calculateInitialRoundScale(isRoundScreen = false, viewportSize = viewport, fittedSize = fitted)
        assertEquals(1.0f, scale, 0.01f)
    }

    @Test
    fun translationClampsWithinViewportBoundariesWhenZoomedIn() {
        val viewportWidth = 400f
        val viewportHeight = 400f
        val scale = 2.0f
        val maxOffset = (scale - 1f) * 400f / 2f // 200f

        val inside = Offset(50f, -50f)
        val clampedInside = clampTranslation(inside, scale, viewportWidth, viewportHeight)
        assertEquals(50f, clampedInside.x, 0.01f)
        assertEquals(-50f, clampedInside.y, 0.01f)

        val outside = Offset(350f, -500f)
        val clampedOutside = clampTranslation(outside, scale, viewportWidth, viewportHeight)
        assertEquals(maxOffset, clampedOutside.x, 0.01f)
        assertEquals(-maxOffset, clampedOutside.y, 0.01f)
    }

    @Test
    fun translationResetsToZeroWhenScaleIsOneOrLess() {
        val offset = Offset(100f, 100f)
        assertEquals(Offset.Zero, clampTranslation(offset, 1.0f, 400f, 400f))
        assertEquals(Offset.Zero, clampTranslation(offset, 0.9f, 400f, 400f))
    }

    @Test
    fun anchoringAtTheViewportCenterKeepsTheCenteredContent() {
        val translation = Offset(20f, -10f)
        val anchored = anchorTranslation(translation, 1f, 2f, Offset(200f, 200f), IntSize(400, 400))
        // The point at the center must stay centered, so the translation grows with the zoom ratio.
        assertEquals(40f, anchored.x, 0.01f)
        assertEquals(-20f, anchored.y, 0.01f)
    }

    @Test
    fun anchoringOffCenterMovesContentAwayFromTheFinger() {
        val anchored = anchorTranslation(Offset.Zero, 1f, 2f, Offset(300f, 200f), IntSize(400, 400))
        assertEquals(-100f, anchored.x, 0.01f)
        assertEquals(0f, anchored.y, 0.01f)
    }

    @Test
    fun anchoringKeepsTheFocalPointStable() {
        val viewport = IntSize(400, 400)
        val centroid = Offset(320f, 90f)
        val translation = Offset(-40f, 25f)
        val oldScale = 1.5f
        val newScale = 3f
        val anchored = anchorTranslation(translation, oldScale, newScale, centroid, viewport)

        // The content point under the fingers must map to the same screen position.
        fun contentPointAt(t: Offset, s: Float): Offset =
            (centroid - Offset(viewport.width / 2f, viewport.height / 2f) - t) / s
        val before = contentPointAt(translation, oldScale)
        val after = contentPointAt(anchored, newScale)
        assertEquals(before.x, after.x, 0.01f)
        assertEquals(before.y, after.y, 0.01f)
    }

    @Test
    fun anchoringKeepsTranslationWhenViewportIsUnknown() {
        val translation = Offset(5f, 5f)
        val anchored = anchorTranslation(translation, 1f, 2f, Offset(100f, 100f), IntSize(0, 0))
        assertEquals(translation, anchored)
    }

    @Test
    fun anchoredTranslationIsClampedInsideTheViewport() {
        val anchored = anchorTranslation(Offset.Zero, 1f, 4f, Offset(400f, 200f), IntSize(400, 400))
        val clamped = clampTranslation(anchored, 4f, 400f, 400f)
        // Anchoring on the right edge pushes the content left until the clamp stops it.
        assertEquals(-(4f - 1f) * 400f / 2f, clamped.x, 0.01f)
        assertEquals(0f, clamped.y, 0.01f)
    }
}
