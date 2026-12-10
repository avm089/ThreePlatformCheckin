package com.example.usbformat

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExFatBootRegionBuilderTest {
    @Test fun buildsMatchingMainAndBackupRegions() {
        val layout = ExFatLayoutPlanner.plan(32L * 1024L * 1024L * 1024L, 512)
        val regions = ExFatBootRegionBuilder.build(layout, 0x1234ABCDL)

        assertEquals(12 * 512, regions.main.size)
        assertArrayEquals(regions.main, regions.backup)
        assertEquals("EXFAT   ", String(regions.main, 3, 8, Charsets.US_ASCII))
        assertEquals(0x55, regions.main[510].toInt() and 0xFF)
        assertEquals(0xAA, regions.main[511].toInt() and 0xFF)
        assertEquals(layout.partitionStartSector, readLong(regions.main, 64))
        assertEquals(layout.volumeSectorCount, readLong(regions.main, 72))
        assertEquals(layout.fatOffset, readUInt(regions.main, 80))
        assertEquals(layout.fatLength, readUInt(regions.main, 84))
        assertEquals(layout.clusterHeapOffset, readUInt(regions.main, 88))
        assertEquals(layout.clusterCount, readUInt(regions.main, 92))
        assertEquals(layout.rootDirectoryCluster, readUInt(regions.main, 96))
        assertEquals(0x1234ABCDL, readUInt(regions.main, 100))
        assertTrue(regions.checksum in 0L..0xFFFFFFFFL)
        for (offset in (11 * 512) until (12 * 512) step 4) {
            assertEquals(regions.checksum, readUInt(regions.main, offset))
        }
    }

    @Test fun supports4096ByteLogicalSectors() {
        val layout = ExFatLayoutPlanner.plan(64L * 1024L * 1024L * 1024L, 4096)
        val regions = ExFatBootRegionBuilder.build(layout, 7L)
        assertEquals(12 * 4096, regions.main.size)
        assertEquals(0x55, regions.main[4094].toInt() and 0xFF)
        assertEquals(0xAA, regions.main[4095].toInt() and 0xFF)
    }

    private fun readUInt(data: ByteArray, offset: Int): Long {
        var value = 0L
        for (i in 0..3) value = value or ((data[offset + i].toLong() and 0xFFL) shl (8 * i))
        return value
    }

    private fun readLong(data: ByteArray, offset: Int): Long {
        var value = 0L
        for (i in 0..7) value = value or ((data[offset + i].toLong() and 0xFFL) shl (8 * i))
        return value
    }
}
