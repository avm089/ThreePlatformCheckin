package com.example.usbformat

/**
 * Serializes exFAT metadata into sector/cluster-sized byte arrays.
 *
 * Output is an in-memory image plan only. This class performs no USB I/O and
 * must not be connected to a device writer until the format is independently
 * validated against exFAT specifications and a read-back verification path.
 */
object ExFatMetadataImageBuilder {
    private const val MAX_FAT_IMAGE_BYTES = 128L * 1024L * 1024L

    data class Image(
        val fatStartSector: Long,
        val fatBytes: ByteArray,
        val bitmapStartSector: Long,
        val bitmapBytes: ByteArray,
        val upCaseStartSector: Long,
        val upCaseBytes: ByteArray,
        val rootDirectoryStartSector: Long,
        val rootDirectoryBytes: ByteArray
    )

    fun build(layout: ExFatLayout, metadata: ExFatMetadataBuilder.Metadata): Image {
        require(layout.logicalSectorSize in setOf(512, 4096))
        require(layout.sectorsPerCluster > 0)
        require(metadata.bitmapFirstCluster >= 2L)
        require(metadata.upCaseFirstCluster >= 2L)
        require(metadata.lastAllocatedCluster <= layout.clusterCount + 1L)

        val fatBytesLong = Math.multiplyExact(layout.fatLength, layout.logicalSectorSize.toLong())
        require(fatBytesLong in 1L..MAX_FAT_IMAGE_BYTES) {
            "FAT 镜像超过当前内存构建上限"
        }
        val fatBytes = ByteArray(fatBytesLong.toInt())
        for ((cluster, value) in metadata.fatEntries) {
            require(cluster in 0L..(layout.clusterCount + 1L))
            require(value in 0L..0xFFFFFFFFL)
            val offset = Math.multiplyExact(cluster, 4L)
            require(offset + 4L <= fatBytes.size.toLong()) { "FAT 项超出 FAT 区域" }
            putUInt32(fatBytes, offset.toInt(), value)
        }

        val clusterSize = layout.clusterSizeBytes
        val bitmapCapacity = Math.multiplyExact(metadata.bitmapClusterCount, clusterSize)
        require(bitmapCapacity >= metadata.allocationBitmap.size.toLong())
        require(bitmapCapacity <= Int.MAX_VALUE.toLong())
        val bitmapBytes = ByteArray(bitmapCapacity.toInt())
        metadata.allocationBitmap.copyInto(bitmapBytes)

        require(metadata.upCaseLength == metadata.upCaseTable.size.toLong())
        require(metadata.upCaseLength <= clusterSize) { "Up-case 表当前需要多个簇，布局不支持" }
        val upCaseBytes = ByteArray(clusterSize.toInt())
        metadata.upCaseTable.copyInto(upCaseBytes)

        require(metadata.rootDirectoryCluster.size == clusterSize.toInt())
        val rootStart = clusterToSector(layout, layout.rootDirectoryCluster)
        val bitmapStart = clusterToSector(layout, metadata.bitmapFirstCluster)
        val upCaseStart = clusterToSector(layout, metadata.upCaseFirstCluster)

        require(bitmapStart >= layout.clusterHeapOffset)
        require(upCaseStart >= layout.clusterHeapOffset)
        require(rootStart >= layout.clusterHeapOffset)
        require(bitmapStart + bitmapCapacity / layout.logicalSectorSize <= layout.volumeSectorCount)
        require(upCaseStart + layout.sectorsPerCluster <= layout.volumeSectorCount)
        require(rootStart + layout.sectorsPerCluster <= layout.volumeSectorCount)

        return Image(
            fatStartSector = layout.fatOffset,
            fatBytes = fatBytes,
            bitmapStartSector = bitmapStart,
            bitmapBytes = bitmapBytes,
            upCaseStartSector = upCaseStart,
            upCaseBytes = upCaseBytes,
            rootDirectoryStartSector = rootStart,
            rootDirectoryBytes = metadata.rootDirectoryCluster.copyOf()
        )
    }

    private fun clusterToSector(layout: ExFatLayout, cluster: Long): Long {
        require(cluster in 2L..(layout.clusterCount + 1L))
        val clusterIndex = cluster - 2L
        return Math.addExact(
            layout.clusterHeapOffset,
            Math.multiplyExact(clusterIndex, layout.sectorsPerCluster.toLong())
        )
    }

    private fun putUInt32(dst: ByteArray, offset: Int, value: Long) {
        for (i in 0..3) dst[offset + i] = (value ushr (8 * i)).toByte()
    }
}
