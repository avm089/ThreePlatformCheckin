package com.example.usbformat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExFatLayoutPlannerTest {
    @Test fun plansAligned512ByteVolume() {
        val layout = ExFatLayoutPlanner.plan(32L * 1024L * 1024L * 1024L, 512)
        assertEquals(2048L, layout.partitionStartSector)
        assertEquals(512, layout.logicalSectorSize)
        assertEquals(256, layout.sectorsPerCluster)
        assertEquals(24L, layout.fatOffset)
        assertEquals((32L * 1024L * 1024L * 1024L) / 512L - 2048L - 33L, layout.volumeSectorCount)
        assertTrue(layout.clusterHeapOffset % layout.sectorsPerCluster == 0L)
        assertTrue(layout.fatLength * 512L >= (layout.clusterCount + 2L) * 4L)
    }

    @Test fun plansAligned4096ByteVolume() {
        val layout = ExFatLayoutPlanner.plan(64L * 1024L * 1024L * 1024L, 4096)
        assertEquals(256L, layout.partitionStartSector)
        assertEquals(4096, layout.logicalSectorSize)
        assertEquals(32, layout.sectorsPerCluster)
        assertTrue(layout.clusterHeapOffset % layout.sectorsPerCluster == 0L)
        assertTrue(layout.clusterCount > 0L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnsupportedSectorSize() {
        ExFatLayoutPlanner.plan(8L * 1024L * 1024L * 1024L, 1024)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsTooSmallDevice() {
        ExFatLayoutPlanner.plan(512L * 512L, 512)
    }
}
