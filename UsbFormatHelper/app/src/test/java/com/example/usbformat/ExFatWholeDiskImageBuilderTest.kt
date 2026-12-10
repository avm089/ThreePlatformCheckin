package com.example.usbformat

import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExFatWholeDiskImageBuilderTest {
    @Test fun createsNonOverlappingWholeDiskPlanWithBackupGpt() {
        val bytes = 32L * 1024L * 1024L * 1024L
        val plan = ExFatWholeDiskImageBuilder.build(bytes, 512,
            UUID.fromString("01234567-89AB-CDEF-0123-456789ABCDEF"),
            UUID.fromString("11111111-2222-3333-4444-555555555555"), 0x1234ABCDL, "MYUSB")
        assertEquals(bytes / 512L, plan.deviceSectorCount)
        assertEquals(0L, plan.extents.first().startLba)
        assertEquals("protective-mbr", plan.extents.first().label)
        assertTrue(plan.extents.any { it.label == "exfat-main-boot-region" && it.startLba == plan.layout.partitionStartSector })
        assertTrue(plan.extents.any { it.label == "exfat-backup-boot-region" && it.startLba == plan.layout.partitionStartSector + 12L })
        assertEquals("gpt-backup-header", plan.extents.last().label)
        var end = 0L
        for (extent in plan.extents) {
            assertTrue(extent.startLba >= end)
            assertEquals(0L, extent.bytes.size.toLong() % plan.sectorSize)
            end = extent.startLba + extent.bytes.size / plan.sectorSize
        }
    }
}
