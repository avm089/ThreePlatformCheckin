package com.example.usbformat

/**
 * Computes a conservative exFAT volume geometry without touching a device.
 *
 * This is a planning primitive only: it does not create a partition table,
 * boot region, FAT, allocation bitmap, up-case table, or directory entries.
 */
data class ExFatLayout(
    val logicalSectorSize: Int,
    val partitionStartSector: Long,
    val volumeSectorCount: Long,
    val sectorsPerCluster: Int,
    val fatOffset: Long,
    val fatLength: Long,
    val clusterHeapOffset: Long,
    val clusterCount: Long,
    val rootDirectoryCluster: Long = 2L
) {
    val clusterSizeBytes: Long
        get() = logicalSectorSize.toLong() * sectorsPerCluster
}

object ExFatLayoutPlanner {
    private const val MIB = 1024L * 1024L
    private const val FAT_OFFSET_SECTORS = 24L
    private const val GPT_ENTRY_ARRAY_BYTES = 128L * 128L
    private const val FAT_ENTRY_BYTES = 4L
    private const val RESERVED_CLUSTERS = 2L
    private const val MAX_CLUSTER_COUNT = 0xFFFFFFF5L

    /**
     * @param deviceBytes exact device capacity in bytes from READ CAPACITY.
     * @param sectorSize logical block size (512 or 4096 bytes).
     *
     * Throws IllegalArgumentException for unsupported or unsafe geometry.
     */
    fun plan(deviceBytes: Long, sectorSize: Int): ExFatLayout {
        require(sectorSize == 512 || sectorSize == 4096) {
            "仅支持 512 或 4096 字节逻辑扇区"
        }
        require(deviceBytes > 0L && deviceBytes % sectorSize == 0L) {
            "设备容量无效或不是逻辑扇区的整数倍"
        }

        val sectorsPerMiB = MIB / sectorSize
        val partitionStart = sectorsPerMiB
        val totalDeviceSectors = deviceBytes / sectorSize
        require(totalDeviceSectors > partitionStart + FAT_OFFSET_SECTORS + 32L) {
            "设备容量太小，无法建立安全的 exFAT 分区"
        }

        val gptEntrySectors = ceilDiv(GPT_ENTRY_ARRAY_BYTES, sectorSize.toLong())
        // Keep the backup GPT entry array and header at the physical end of disk.
        val volumeSectors = totalDeviceSectors - partitionStart - gptEntrySectors - 1L
        // 128 KiB clusters are widely supported and avoid excessive FAT size.
        val clusterBytes = 128L * 1024L
        val sectorsPerCluster = (clusterBytes / sectorSize).toInt()
        require(sectorsPerCluster > 0 && sectorsPerCluster and (sectorsPerCluster - 1) == 0) {
            "无法选择有效的簇大小"
        }

        var fatLength = 1L
        var clusterHeapOffset = alignUp(FAT_OFFSET_SECTORS + fatLength, sectorsPerCluster.toLong())
        var clusterCount = (volumeSectors - clusterHeapOffset) / sectorsPerCluster

        // Iterate to a stable FAT length; bound iterations against malformed geometry.
        repeat(32) {
            require(clusterCount in 1L..MAX_CLUSTER_COUNT) {
                "容量超出当前 exFAT 布局器支持范围"
            }
            val requiredFatBytes = Math.multiplyExact(clusterCount + RESERVED_CLUSTERS, FAT_ENTRY_BYTES)
            val nextFatLength = ceilDiv(requiredFatBytes, sectorSize.toLong())
            val nextHeapOffset = alignUp(FAT_OFFSET_SECTORS + nextFatLength, sectorsPerCluster.toLong())
            val nextClusterCount = (volumeSectors - nextHeapOffset) / sectorsPerCluster
            if (nextFatLength == fatLength && nextHeapOffset == clusterHeapOffset &&
                nextClusterCount == clusterCount) {
                return ExFatLayout(
                    logicalSectorSize = sectorSize,
                    partitionStartSector = partitionStart,
                    volumeSectorCount = volumeSectors,
                    sectorsPerCluster = sectorsPerCluster,
                    fatOffset = FAT_OFFSET_SECTORS,
                    fatLength = fatLength,
                    clusterHeapOffset = clusterHeapOffset,
                    clusterCount = clusterCount
                )
            }
            fatLength = nextFatLength
            clusterHeapOffset = nextHeapOffset
            clusterCount = nextClusterCount
        }
        throw IllegalArgumentException("exFAT FAT/簇布局未能收敛")
    }

    private fun ceilDiv(value: Long, divisor: Long): Long =
        Math.addExact(value, divisor - 1L) / divisor

    private fun alignUp(value: Long, alignment: Long): Long {
        require(alignment > 0L && alignment and (alignment - 1L) == 0L)
        return Math.addExact(value, alignment - 1L) and -alignment
    }
}
