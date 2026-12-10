package com.example.usbformat

/**
 * Builds the two exFAT boot regions in memory only.
 *
 * This class does not write to USB. The caller must not treat these bytes as a
 * complete filesystem: FAT, allocation bitmap, up-case table and root directory
 * still need to be created before a volume is usable.
 */
object ExFatBootRegionBuilder {
    private const val BOOT_REGION_SECTORS = 12
    private const val CHECKSUM_SECTOR_INDEX = 11
    private const val OEM_NAME = "EXFAT   "
    private const val REVISION_1_00 = 0x0100

    data class BootRegions(
        val main: ByteArray,
        val backup: ByteArray,
        val checksum: Long
    )

    fun build(layout: ExFatLayout, volumeSerial: Long): BootRegions {
        val sectorSize = layout.logicalSectorSize
        require(sectorSize == 512 || sectorSize == 4096) { "不支持的扇区大小" }
        require(layout.volumeSectorCount >= BOOT_REGION_SECTORS.toLong() * 2L)
        require(layout.partitionStartSector >= 0L)
        require(layout.fatOffset >= BOOT_REGION_SECTORS)
        require(layout.fatLength > 0L)
        require(layout.clusterHeapOffset > layout.fatOffset + layout.fatLength)
        require(layout.clusterCount > 0L)

        val regionSize = Math.multiplyExact(sectorSize, BOOT_REGION_SECTORS)
        val main = ByteArray(regionSize)
        val backup = ByteArray(regionSize)

        buildBootRegion(main, layout, volumeSerial)
        buildBootRegion(backup, layout, volumeSerial)

        val checksum = calculateChecksum(main, sectorSize)
        fillChecksumSector(main, sectorSize, checksum)
        fillChecksumSector(backup, sectorSize, checksum)

        return BootRegions(main, backup, checksum)
    }

    private fun buildBootRegion(region: ByteArray, layout: ExFatLayout, serial: Long) {
        val sectorSize = layout.logicalSectorSize
        val boot = region
        boot[0] = 0xEB.toByte()
        boot[1] = 0x76
        boot[2] = 0x90.toByte()
        putAscii(boot, 3, OEM_NAME)
        // Bytes 11..63: MustBeZero.
        putLong(boot, 64, layout.partitionStartSector)
        putLong(boot, 72, layout.volumeSectorCount)
        putInt(boot, 80, layout.fatOffset)
        putInt(boot, 84, layout.fatLength)
        putInt(boot, 88, layout.clusterHeapOffset)
        putInt(boot, 92, layout.clusterCount)
        putInt(boot, 96, layout.rootDirectoryCluster)
        putInt(boot, 100, serial)
        putShort(boot, 104, REVISION_1_00)
        putShort(boot, 106, 0) // VolumeFlags
        boot[108] = log2(sectorSize).toByte()
        boot[109] = log2(layout.sectorsPerCluster).toByte()
        boot[110] = 1 // NumberOfFats
        boot[111] = 0x80.toByte() // DriveSelect
        boot[112] = 0xFF.toByte() // PercentInUse: unknown
        boot[sectorSize - 2] = 0x55
        boot[sectorSize - 1] = 0xAA.toByte()

        // Extended boot sectors 1..8. Signature is the final four bytes.
        for (index in 1..8) {
            val base = index * sectorSize
            region[base + sectorSize - 4] = 0x00
            region[base + sectorSize - 3] = 0x00
            region[base + sectorSize - 2] = 0x55
            region[base + sectorSize - 1] = 0xAA.toByte()
        }
        // OEM parameters sector (9) and reserved sector (10) remain zero.
    }

    private fun calculateChecksum(region: ByteArray, sectorSize: Int): Long {
        val checksumBytes = CHECKSUM_SECTOR_INDEX * sectorSize
        var sum = 0L
        for (i in 0 until checksumBytes) {
            // These three boot-sector bytes are excluded by the exFAT checksum rule.
            if (i == 106 || i == 107 || i == 112) continue
            sum = ((sum ushr 1) or (sum shl 31)) and 0xFFFFFFFFL
            sum = (sum + (region[i].toLong() and 0xFFL)) and 0xFFFFFFFFL
        }
        return sum
    }

    private fun fillChecksumSector(region: ByteArray, sectorSize: Int, checksum: Long) {
        val start = CHECKSUM_SECTOR_INDEX * sectorSize
        for (offset in start until start + sectorSize step 4) {
            putInt(region, offset, checksum)
        }
    }

    private fun putAscii(dst: ByteArray, offset: Int, value: String) {
        value.toByteArray(Charsets.US_ASCII).copyInto(dst, offset)
    }

    private fun putShort(dst: ByteArray, offset: Int, value: Int) {
        dst[offset] = value.toByte()
        dst[offset + 1] = (value ushr 8).toByte()
    }

    private fun putInt(dst: ByteArray, offset: Int, value: Long) {
        require(value in 0L..0xFFFFFFFFL) { "exFAT 字段超出 32 位范围" }
        for (i in 0..3) dst[offset + i] = (value ushr (8 * i)).toByte()
    }

    private fun putLong(dst: ByteArray, offset: Int, value: Long) {
        require(value >= 0L) { "exFAT 字段不能为负数" }
        for (i in 0..7) dst[offset + i] = (value ushr (8 * i)).toByte()
    }

    private fun log2(value: Int): Int {
        require(value > 0 && value and (value - 1) == 0) { "数值必须是 2 的幂" }
        return Integer.numberOfTrailingZeros(value)
    }
}
