package com.example.usbformat

import java.util.UUID
import java.util.zip.CRC32

/** In-memory protective MBR + single-partition GPT generator. No device I/O. */
object GptPartitionTableBuilder {
    private const val HEADER_SIZE = 92
    private const val ENTRY_COUNT = 128
    private const val ENTRY_SIZE = 128
    private const val ENTRIES_BYTES = ENTRY_COUNT * ENTRY_SIZE
    private val BASIC_DATA = UUID.fromString("EBD0A0A2-B9E5-4433-87C0-68B6B72699C7")

    data class Image(
        val protectiveMbr: ByteArray,
        val primaryHeader: ByteArray,
        val primaryEntries: ByteArray,
        val backupEntries: ByteArray,
        val backupHeader: ByteArray,
        val firstUsableLba: Long,
        val lastUsableLba: Long,
        val partitionFirstLba: Long,
        val partitionLastLba: Long,
        val backupEntriesLba: Long
    )

    fun build(
        deviceSectorCount: Long,
        sectorSize: Int,
        layout: ExFatLayout,
        diskGuid: UUID,
        partitionGuid: UUID,
        partitionName: String = "USB"
    ): Image {
        require(sectorSize == 512 || sectorSize == 4096)
        require(layout.logicalSectorSize == sectorSize && deviceSectorCount > 100L)
        val lastLba = deviceSectorCount - 1L
        val entrySectors = ceilDiv(ENTRIES_BYTES.toLong(), sectorSize.toLong())
        val firstUsable = 2L + entrySectors
        val lastUsable = lastLba - entrySectors - 1L
        val first = layout.partitionStartSector
        val last = Math.addExact(first, layout.volumeSectorCount) - 1L
        require(first >= firstUsable && last <= lastUsable && last >= first)

        val entries = ByteArray(ENTRIES_BYTES)
        putGuid(entries, 0, BASIC_DATA)
        putGuid(entries, 16, partitionGuid)
        putU64(entries, 32, first)
        putU64(entries, 40, last)
        partitionName.take(36).forEachIndexed { i, c -> putU16(entries, 56 + i * 2, c.code) }
        val entriesCrc = crc(entries)
        val backupEntriesLba = lastLba - entrySectors
        val primaryHeader = header(sectorSize, 1L, lastLba, firstUsable, lastUsable, diskGuid, 2L, entriesCrc)
        val backupHeader = header(sectorSize, lastLba, 1L, firstUsable, lastUsable, diskGuid, backupEntriesLba, entriesCrc)

        val mbr = ByteArray(sectorSize)
        val o = 446
        mbr[o + 1] = 0x02
        mbr[o + 4] = 0xEE.toByte()
        mbr[o + 5] = 0xFF.toByte()
        mbr[o + 6] = 0xFF.toByte()
        mbr[o + 7] = 0xFF.toByte()
        putU32(mbr, o + 8, 1L)
        putU32(mbr, o + 12, minOf(deviceSectorCount - 1L, 0xFFFFFFFFL))
        mbr[510] = 0x55
        mbr[511] = 0xAA.toByte()

        return Image(mbr, primaryHeader, entries.copyOf(), entries.copyOf(), backupHeader,
            firstUsable, lastUsable, first, last, backupEntriesLba)
    }

    private fun header(
        sectorSize: Int, current: Long, backup: Long, first: Long, last: Long,
        diskGuid: UUID, entriesLba: Long, entriesCrc: Long
    ): ByteArray {
        val h = ByteArray(sectorSize)
        byteArrayOf(0x45,0x46,0x49,0x20,0x50,0x41,0x52,0x54).copyInto(h)
        putU32(h, 8, 0x00010000L)
        putU32(h, 12, HEADER_SIZE.toLong())
        putU64(h, 24, current)
        putU64(h, 32, backup)
        putU64(h, 40, first)
        putU64(h, 48, last)
        putGuid(h, 56, diskGuid)
        putU64(h, 72, entriesLba)
        putU32(h, 80, ENTRY_COUNT.toLong())
        putU32(h, 84, ENTRY_SIZE.toLong())
        putU32(h, 88, entriesCrc)
        putU32(h, 16, crc(h.copyOfRange(0, HEADER_SIZE)))
        return h
    }

    private fun putGuid(dst: ByteArray, off: Int, id: UUID) {
        val most = id.mostSignificantBits
        val least = id.leastSignificantBits
        putU32(dst, off, (most ushr 32) and 0xFFFFFFFFL)
        putU16(dst, off + 4, ((most ushr 16) and 0xFFFF).toInt())
        putU16(dst, off + 6, (most and 0xFFFF).toInt())
        for (i in 0..7) dst[off + 8 + i] = (least ushr (56 - i * 8)).toByte()
        // putU32/putU16 already emitted the first three GUID fields little-endian.
    }

    private fun reverse(a: ByteArray, off: Int, n: Int) {
        for (i in 0 until n / 2) { val t=a[off+i]; a[off+i]=a[off+n-1-i]; a[off+n-1-i]=t }
    }
    private fun putU16(a: ByteArray, o: Int, v: Int) { a[o]=v.toByte(); a[o+1]=(v ushr 8).toByte() }
    private fun putU32(a: ByteArray, o: Int, v: Long) {
        require(v in 0L..0xFFFFFFFFL); for(i in 0..3) a[o+i]=(v ushr (8*i)).toByte()
    }
    private fun putU64(a: ByteArray, o: Int, v: Long) {
        require(v >= 0L); for(i in 0..7) a[o+i]=(v ushr (8*i)).toByte()
    }
    private fun crc(a: ByteArray): Long { val c=CRC32(); c.update(a); return c.value }
    private fun ceilDiv(v: Long, d: Long): Long = Math.addExact(v, d - 1L) / d
}
