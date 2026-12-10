package com.example.usbformat

import java.util.UUID
import java.util.zip.CRC32
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GptPartitionTableBuilderTest {
    @Test fun createsValidPrimaryAndBackupGptStructures() {
        val bytes = 64L * 1024L * 1024L * 1024L
        val layout = ExFatLayoutPlanner.plan(bytes, 512)
        val image = GptPartitionTableBuilder.build(bytes / 512, 512, layout,
            UUID.fromString("01234567-89AB-CDEF-0123-456789ABCDEF"),
            UUID.fromString("11111111-2222-3333-4444-555555555555"))
        assertEquals(0x55, image.protectiveMbr[510].toInt() and 255)
        assertEquals(0xAA, image.protectiveMbr[511].toInt() and 255)
        assertEquals(0xEE, image.protectiveMbr[450].toInt() and 255)
        // GPT GUID's first three fields are stored little-endian.
        assertEquals(0xA2, image.primaryEntries[0].toInt() and 255)
        assertEquals(0xA0, image.primaryEntries[1].toInt() and 255)
        assertEquals(0xD0, image.primaryEntries[2].toInt() and 255)
        assertEquals(0xEB, image.primaryEntries[3].toInt() and 255)
        assertEquals("EFI PART", String(image.primaryHeader, 0, 8, Charsets.US_ASCII))
        assertEquals("EFI PART", String(image.backupHeader, 0, 8, Charsets.US_ASCII))
        assertEquals(image.primaryEntries.toList(), image.backupEntries.toList())
        assertEquals(crc(image.primaryEntries), readU32(image.primaryHeader, 88))
        assertEquals(crc(image.backupEntries), readU32(image.backupHeader, 88))
        assertEquals(headerCrc(image.primaryHeader), readU32(image.primaryHeader, 16))
        assertEquals(headerCrc(image.backupHeader), readU32(image.backupHeader, 16))
        assertTrue(image.partitionFirstLba >= image.firstUsableLba)
        assertTrue(image.partitionLastLba <= image.lastUsableLba)
    }

    @Test fun supports4096ByteSectors() {
        val bytes = 16L * 1024L * 1024L * 1024L
        val layout = ExFatLayoutPlanner.plan(bytes, 4096)
        val image = GptPartitionTableBuilder.build(bytes / 4096, 4096, layout, UUID.randomUUID(), UUID.randomUUID())
        assertEquals(4096, image.primaryHeader.size)
        assertEquals(4096, image.backupHeader.size)
    }

    private fun crc(a: ByteArray): Long { val c=CRC32(); c.update(a); return c.value }
    private fun headerCrc(a: ByteArray): Long {
        val b=a.copyOfRange(0,92); for(i in 16..19) b[i]=0; return crc(b)
    }
    private fun readU32(a: ByteArray, o: Int): Long {
        var v=0L; for(i in 0..3) v=v or ((a[o+i].toLong() and 255L) shl (8*i)); return v
    }
}
