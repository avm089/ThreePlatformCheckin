package com.example.usbformat

import java.util.UUID

/** In-memory whole-disk layout only. No USB writer and no device modification. */
object ExFatWholeDiskImageBuilder {
    data class WriteExtent(val startLba: Long, val bytes: ByteArray, val label: String)
    data class Plan(val sectorSize: Int, val deviceSectorCount: Long, val layout: ExFatLayout, val extents: List<WriteExtent>)

    fun build(deviceBytes: Long, sectorSize: Int, diskGuid: UUID, partitionGuid: UUID,
              volumeSerial: Long, volumeLabel: String = "USB"): Plan {
        require(volumeSerial in 0L..0xFFFFFFFFL)
        val layout = ExFatLayoutPlanner.plan(deviceBytes, sectorSize)
        val deviceSectors = deviceBytes / sectorSize
        val gpt = GptPartitionTableBuilder.build(deviceSectors, sectorSize, layout, diskGuid, partitionGuid, volumeLabel)
        val boot = ExFatBootRegionBuilder.build(layout, volumeSerial)
        val metadata = ExFatMetadataBuilder.build(layout, volumeLabel)
        val image = ExFatMetadataImageBuilder.build(layout, metadata)
        val extents = mutableListOf<WriteExtent>()

        fun add(lba: Long, bytes: ByteArray, label: String) {
            require(lba >= 0L && bytes.isNotEmpty())
            require(bytes.size.toLong() % sectorSize.toLong() == 0L) { label + " 数据长度不是逻辑扇区的整数倍" }
            val sectors = bytes.size.toLong() / sectorSize
            require(Math.addExact(lba, sectors) <= deviceSectors) { label + " 超出设备容量" }
            extents += WriteExtent(lba, bytes, label)
        }

        add(0L, gpt.protectiveMbr, "protective-mbr")
        add(1L, gpt.primaryHeader, "gpt-primary-header")
        add(2L, gpt.primaryEntries, "gpt-primary-entries")
        add(layout.partitionStartSector, boot.main, "exfat-main-boot-region")
        add(layout.partitionStartSector + 12L, boot.backup, "exfat-backup-boot-region")
        add(layout.partitionStartSector + image.fatStartSector, image.fatBytes, "exfat-fat")
        add(layout.partitionStartSector + image.bitmapStartSector, image.bitmapBytes, "exfat-allocation-bitmap")
        add(layout.partitionStartSector + image.upCaseStartSector, image.upCaseBytes, "exfat-upcase-table")
        add(layout.partitionStartSector + image.rootDirectoryStartSector, image.rootDirectoryBytes, "exfat-root-directory")
        add(gpt.backupEntriesLba, gpt.backupEntries, "gpt-backup-entries")
        add(deviceSectors - 1L, gpt.backupHeader, "gpt-backup-header")

        val sorted = extents.sortedBy { it.startLba }
        var previousEnd = 0L
        for (extent in sorted) {
            val count = extent.bytes.size.toLong() / sectorSize
            require(extent.startLba >= previousEnd) { "写入区域重叠：" + extent.label }
            previousEnd = Math.addExact(extent.startLba, count)
        }
        return Plan(sectorSize, deviceSectors, layout, sorted)
    }
}
