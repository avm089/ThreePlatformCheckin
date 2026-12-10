package com.example.usbformat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExFatMetadataImageBuilderTest {
    @Test fun serializesMetadataAtExpectedVolumeRelativeSectors() {
        val layout = ExFatLayoutPlanner.plan(32L * 1024L * 1024L * 1024L, 512)
        val metadata = ExFatMetadataBuilder.build(layout, "MYUSB")
        val image = ExFatMetadataImageBuilder.build(layout, metadata)

        assertEquals(layout.fatLength * layout.logicalSectorSize, image.fatBytes.size.toLong())
        assertEquals(
            layout.clusterHeapOffset + (metadata.bitmapFirstCluster - 2L) * layout.sectorsPerCluster,
            image.bitmapStartSector
        )
        assertEquals(
            layout.clusterHeapOffset + (metadata.upCaseFirstCluster - 2L) * layout.sectorsPerCluster,
            image.upCaseStartSector
        )
        assertEquals(
            layout.clusterHeapOffset + (layout.rootDirectoryCluster - 2L) * layout.sectorsPerCluster,
            image.rootDirectoryStartSector
        )
        assertEquals(layout.clusterSizeBytes, image.upCaseBytes.size.toLong())
        assertEquals(layout.clusterSizeBytes, image.rootDirectoryBytes.size.toLong())
        assertTrue(image.bitmapBytes.size.toLong() >= metadata.allocationBitmap.size.toLong())
        assertEquals(0xF8, image.fatBytes[0].toInt() and 0xFF)
        assertEquals(0xFF, image.fatBytes[4].toInt() and 0xFF)
        assertEquals(0x81, image.rootDirectoryBytes[0].toInt() and 0xFF)
    }
}
