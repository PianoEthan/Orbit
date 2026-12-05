package com.qx.orbit.bili.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageSavePlanTest {

    @Test
    fun scopedStorageTargetsAlbumAndKeepsEntryPending() {
        val plan = imageSavePlan("Orbit_1.jpg", "image/jpeg", sdkInt = 34, picturesDirectory = "Pictures")
        assertEquals("Orbit_1.jpg", plan.displayName)
        assertEquals("image/jpeg", plan.mimeType)
        assertEquals("Pictures/Orbit", plan.relativePath)
        assertTrue(plan.pending)
        assertFalse(plan.needsLegacyPermission)
        assertTrue(imageSaveFinalizesPending(34))
    }

    @Test
    fun androidTenIsTheFirstScopedStorageVersion() {
        val plan = imageSavePlan("Orbit_29.png", "image/png", sdkInt = 29, picturesDirectory = "Pictures")
        assertEquals("Pictures/Orbit", plan.relativePath)
        assertTrue(plan.pending)
        assertFalse(plan.needsLegacyPermission)
        assertTrue(imageSaveFinalizesPending(29))
    }

    @Test
    fun legacyStorageNeedsWritePermissionAndHasNoPendingColumn() {
        val plan = imageSavePlan("Orbit_2.webp", "image/webp", sdkInt = 28, picturesDirectory = "Pictures")
        assertNull(plan.relativePath)
        assertFalse(plan.pending)
        assertTrue(plan.needsLegacyPermission)
        assertFalse(imageSaveFinalizesPending(28))
    }
}
