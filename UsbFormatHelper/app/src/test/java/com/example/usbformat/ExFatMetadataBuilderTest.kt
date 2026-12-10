package com.example.usbformat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExFatMetadataBuilderTest {
    @Test fun buildsInitialFatBitmapUpcaseAndRootDirectory() {
        val layout = ExFatLayoutPlanner.plan(32L * 1024L * 1024L * 1024L, 512)
        val metadata = ExFatMetadataBuilder.build(layout, "MYUSB")

        assertEquals(0xFFFFFFF8L, metadata.fatEntries[0L])
        assertEquals(0xFFFFFFFFL, metadata.fatEntries[1L])
        assertEquals(0xFFFFFFFFL, metadata.fatEntries[2L])
        val expectedBitmapNext = if (metadata.bitmapClusterCount == 1L) 0xFFFFFFFFL
            else metadata.bitmapFirstCluster + 1L
        assertEquals(expectedBitmapNext, metadata.fatEntries[metadata.bitmapFirstCluster])
        assertEquals(0xFFFFFFFFL, metadata.fatEntries[metadata.bitmapFirstCluster + metadata.bitmapClusterCount - 1L])
        assertEquals(0xFFFFFFFFL, metadata.fatEntries[metadata.upCaseFirstCluster])

        assertEquals((layout.clusterCount + 7L) / 8L, metadata.allocationBitmap.size.toLong())
        assertTrue(metadata.allocationBitmap[0].toInt() and 0x07 == 0x07)
        assertTrue(metadata.upCaseTable.size < 65536 * 2)
        val decoded = decodeUpCase(metadata.upCaseTable)
        assertEquals(65536, decoded.size)
        assertEquals('A'.code, decoded['a'.code])
        assertEquals('A'.code, decoded['A'.code])
        assertEquals(0xFFFF, decoded[0xFFFF])
        assertEquals(metadata.upCaseChecksum, rotateAddChecksum(metadata.upCaseTable))

        assertEquals(0x81, metadata.rootDirectoryCluster[0].toInt() and 0xFF)
        assertEquals(0x82, metadata.rootDirectoryCluster[32].toInt() and 0xFF)
        assertEquals(0x83, metadata.rootDirectoryCluster[64].toInt() and 0xFF)
        assertEquals(5, metadata.rootDirectoryCluster[65].toInt() and 0xFF)
        assertEquals(metadata.bitmapFirstCluster, readUInt32(metadata.rootDirectoryCluster, 20))
        assertEquals(metadata.upCaseFirstCluster, readUInt32(metadata.rootDirectoryCluster, 52))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyVolumeLabel() {
        val layout = ExFatLayoutPlanner.plan(8L * 1024L * 1024L * 1024L, 512)
        ExFatMetadataBuilder.build(layout, "")
    }

    private fun decodeUpCase(encoded: ByteArray): IntArray {
        val result = IntArray(65536)
        var input = 0
        var output = 0
        while (input < encoded.size) {
            val value = readUInt16(encoded, input).toInt()
            input += 2
            if (value == 0xFFFF) {
                val count = readUInt16(encoded, input).toInt()
                input += 2
                repeat(count) {
                    result[output] = output
                    output++
                }
            } else {
                result[output++] = value
            }
        }
        assertEquals(65536, output)
        return result
    }

    private fun rotateAddChecksum(bytes: ByteArray): Long {
        var sum = 0L
        for (byte in bytes) {
            sum = ((sum ushr 1) or (sum shl 31)) and 0xFFFFFFFFL
            sum = (sum + (byte.toLong() and 0xFFL)) and 0xFFFFFFFFL
        }
        return sum
    }

    private fun readUInt16(data: ByteArray, offset: Int): Long =
        (data[offset].toLong() and 0xFFL) or
            ((data[offset + 1].toLong() and 0xFFL) shl 8)

    private fun readUInt32(data: ByteArray, offset: Int): Long {
        var result = 0L
        for (i in 0..3) result = result or ((data[offset + i].toLong() and 0xFFL) shl (8 * i))
        return result
    }
}
