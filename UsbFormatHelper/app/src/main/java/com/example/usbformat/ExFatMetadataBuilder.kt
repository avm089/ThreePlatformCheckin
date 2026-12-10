package com.example.usbformat

import java.io.ByteArrayOutputStream

/**
 * Builds the minimum exFAT allocation metadata in memory.
 *
 * This is not a writer and must never be used as evidence that a disk was
 * formatted. It returns the initial FAT entries, allocation bitmap, up-case
 * table and root-directory cluster that a future verified writer must place
 * at their exact cluster-heap locations.
 */
object ExFatMetadataBuilder {
    private const val FAT_EOC = 0xFFFFFFFFL
    private const val FAT_FREE = 0L
    private const val FAT_MEDIA = 0xFFFFFFF8L
    private const val ENTRY_BITMAP = 0x81
    private const val ENTRY_UPCASE = 0x82
    private const val ENTRY_VOLUME_LABEL = 0x83
    private const val MAX_BITMAP_BYTES = 64 * 1024 * 1024
    private const val UPCASE_ENTRIES = 65536

    data class Metadata(
        val fatEntries: Map<Long, Long>,
        val allocationBitmap: ByteArray,
        val upCaseTable: ByteArray,
        val upCaseChecksum: Long,
        val rootDirectoryCluster: ByteArray,
        val bitmapFirstCluster: Long,
        val bitmapClusterCount: Long,
        val upCaseFirstCluster: Long,
        val upCaseLength: Long,
        val lastAllocatedCluster: Long
    )

    fun build(layout: ExFatLayout, volumeLabel: String = "USB"): Metadata {
        require(layout.clusterSizeBytes in 512L..32L * 1024L * 1024L)
        require(layout.clusterCount >= 4L)
        require(layout.rootDirectoryCluster == 2L) { "当前元数据生成器要求根目录簇为 2" }

        val bitmapLengthLong = (layout.clusterCount + 7L) / 8L
        require(bitmapLengthLong in 1L..MAX_BITMAP_BYTES.toLong()) {
            "分配位图过大，当前版本拒绝生成"
        }
        val bitmapLength = bitmapLengthLong.toInt()
        val bitmapClusters = ceilDiv(bitmapLengthLong, layout.clusterSizeBytes)
        val bitmapFirst = 3L
        val upcaseFirst = Math.addExact(bitmapFirst, bitmapClusters)
        val upcase = buildUpCaseTable()
        val upcaseLength = upcase.size.toLong()
        val upcaseClusters = ceilDiv(upcaseLength, layout.clusterSizeBytes)
        require(upcaseClusters == 1L) { "当前版本要求 up-case 表占用一个簇" }
        val lastAllocated = Math.addExact(upcaseFirst, upcaseClusters - 1L)
        require(lastAllocated <= layout.clusterCount + 1L) {
            "设备空间不足以放置 exFAT 系统元数据"
        }

        val bitmap = ByteArray(bitmapLength)
        // Bitmap bit zero describes heap cluster 2. Mark all metadata clusters allocated.
        for (cluster in 2L..lastAllocated) {
            val bit = cluster - 2L
            val byteIndex = (bit ushr 3).toInt()
            bitmap[byteIndex] = (bitmap[byteIndex].toInt() or (1 shl (bit.toInt() and 7))).toByte()
        }

        val upcaseChecksum = rotateAddChecksum(upcase)

        val root = ByteArray(layout.clusterSizeBytes.toInt())
        writeBitmapEntry(root, 0, bitmapFirst, bitmapLengthLong)
        writeUpcaseEntry(root, 32, upcaseChecksum, upcaseFirst, upcaseLength)
        writeVolumeLabelEntry(root, 64, volumeLabel)

        val fat = LinkedHashMap<Long, Long>()
        fat[0L] = FAT_MEDIA
        fat[1L] = FAT_EOC
        fat[2L] = FAT_EOC // Root directory: one cluster.
        for (i in 0 until bitmapClusters) {
            val cluster = bitmapFirst + i
            fat[cluster] = if (i == bitmapClusters - 1L) FAT_EOC else cluster + 1L
        }
        fat[upcaseFirst] = FAT_EOC

        return Metadata(
            fatEntries = fat,
            allocationBitmap = bitmap,
            upCaseTable = upcase,
            upCaseChecksum = upcaseChecksum,
            rootDirectoryCluster = root,
            bitmapFirstCluster = bitmapFirst,
            bitmapClusterCount = bitmapClusters,
            upCaseFirstCluster = upcaseFirst,
            upCaseLength = upcaseLength,
            lastAllocatedCluster = lastAllocated
        )
    }

    /**
     * exFAT compresses runs of unchanged Unicode code units as 0xFFFF/count.
     * 0xFFFF is a marker, so it must never appear as a literal table value.
     */
    private fun buildUpCaseTable(): ByteArray {
        val output = ByteArrayOutputStream()
        var codeUnit = 0
        while (codeUnit < UPCASE_ENTRIES) {
            val upper = Character.toUpperCase(codeUnit.toChar()).code
            if (upper != codeUnit) {
                writeU16(output, upper)
                codeUnit++
                continue
            }

            val runStart = codeUnit
            while (codeUnit < UPCASE_ENTRIES &&
                Character.toUpperCase(codeUnit.toChar()).code == codeUnit &&
                codeUnit - runStart < 0xFFFF) {
                codeUnit++
            }
            val runLength = codeUnit - runStart
            if (runLength >= 2 || runStart == 0xFFFF) {
                writeU16(output, 0xFFFF)
                writeU16(output, runLength)
            } else {
                writeU16(output, runStart)
            }
        }
        return output.toByteArray()
    }

    private fun writeU16(output: ByteArrayOutputStream, value: Int) {
        output.write(value and 0xFF)
        output.write((value ushr 8) and 0xFF)
    }

    private fun writeBitmapEntry(root: ByteArray, offset: Int, firstCluster: Long, length: Long) {
        root[offset] = ENTRY_BITMAP.toByte()
        root[offset + 1] = 0 // First allocation bitmap.
        putInt(root, offset + 20, firstCluster)
        putLong(root, offset + 24, length)
    }

    private fun writeUpcaseEntry(
        root: ByteArray,
        offset: Int,
        checksum: Long,
        firstCluster: Long,
        length: Long
    ) {
        root[offset] = ENTRY_UPCASE.toByte()
        putInt(root, offset + 4, checksum)
        putInt(root, offset + 20, firstCluster)
        putLong(root, offset + 24, length)
    }

    private fun writeVolumeLabelEntry(root: ByteArray, offset: Int, label: String) {
        val safe = label.take(11)
        val encoded = safe.toCharArray().flatMap { c ->
            listOf(c.code and 0xFF, (c.code ushr 8) and 0xFF)
        }
        require(safe.isNotEmpty()) { "卷标不能为空" }
        root[offset] = ENTRY_VOLUME_LABEL.toByte()
        root[offset + 1] = safe.length.toByte()
        for (i in encoded.indices) root[offset + 2 + i] = encoded[i].toByte()
    }

    private fun rotateAddChecksum(bytes: ByteArray): Long {
        var sum = 0L
        for (byte in bytes) {
            sum = ((sum ushr 1) or (sum shl 31)) and 0xFFFFFFFFL
            sum = (sum + (byte.toLong() and 0xFFL)) and 0xFFFFFFFFL
        }
        return sum
    }

    private fun putShort(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = value.toByte()
        dst[offset + 1] = (value ushr 8).toByte()
    }

    private fun putInt(dst: ByteArray, offset: Int, value: Long) {
        require(value in 0L..0xFFFFFFFFL)
        for (i in 0..3) dst[offset + i] = (value ushr (8 * i)).toByte()
    }

    private fun putLong(dst: ByteArray, offset: Int, value: Long) {
        require(value >= 0L)
        for (i in 0..7) dst[offset + i] = (value ushr (8 * i)).toByte()
    }

    private fun ceilDiv(value: Long, divisor: Long): Long =
        Math.addExact(value, divisor - 1L) / divisor
}
