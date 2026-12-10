package com.example.usbformat

import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger

/**
 * Read-only USB Mass Storage Bulk-Only Transport (BOT) diagnostics.
 * Only INQUIRY, READ CAPACITY(10), and READ(10) are implemented.
 * There is deliberately no sector-write or FORMAT UNIT command.
 */
class UsbMassStorageBot private constructor(
    private val connection: UsbDeviceConnection,
    private val intf: UsbInterface,
    private val bulkIn: UsbEndpoint,
    private val bulkOut: UsbEndpoint
) : AutoCloseable {
    data class DeviceInfo(val vendorIdentification: String, val productIdentification: String, val revision: String)
    data class Capacity(val lastLogicalBlockAddress: Long, val logicalBlockSize: Int) {
        val blockCount: Long get() = lastLogicalBlockAddress + 1L
        val capacityBytes: Long get() = Math.multiplyExact(blockCount, logicalBlockSize.toLong())
    }

    private val tagCounter = AtomicInteger(1)
    @Volatile private var closed = false

    @Synchronized fun inquiry(): DeviceInfo {
        val data = command(byteArrayOf(0x12, 0, 0, 0, 36, 0), 36)
        if (data.size != 36) throw IOException("INQUIRY 响应长度错误")
        return DeviceInfo(ascii(data, 8, 8), ascii(data, 16, 16), ascii(data, 32, 4))
    }

    @Synchronized fun readCapacity10(): Capacity {
        val data = command(byteArrayOf(0x25, 0, 0, 0, 0, 0, 0, 0, 0, 0), 8)
        if (data.size != 8) throw IOException("READ CAPACITY 响应长度错误")
        val b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        val lastLba = b.int.toLong() and 0xFFFF_FFFFL
        val blockSize = b.int
        if (lastLba == 0xFFFF_FFFFL) throw IOException("容量超出 READ CAPACITY(10) 范围，需要 READ CAPACITY(16)")
        if (blockSize !in setOf(512, 1024, 2048, 4096)) throw IOException("不支持的逻辑扇区大小：$blockSize")
        return Capacity(lastLba, blockSize)
    }

    /** Reads exactly one logical block. No write method is provided. */
    @Synchronized fun readBlock(lba: Long, logicalBlockSize: Int): ByteArray {
        if (lba < 0 || lba > 0xFFFF_FFFFL) throw IOException("READ(10) LBA 超出范围")
        if (logicalBlockSize !in setOf(512, 1024, 2048, 4096)) throw IOException("逻辑扇区大小无效")
        val cdb = ByteArray(10)
        cdb[0] = 0x28
        putIntBigEndian(cdb, 2, lba.toInt())
        cdb[8] = 1
        return command(cdb, logicalBlockSize)
    }

    private fun command(cdb: ByteArray, expectedInBytes: Int): ByteArray {
        checkOpen()
        if (expectedInBytes <= 0 || expectedInBytes > MAX_TRANSFER) throw IOException("读取长度超出安全限制")
        val tag = tagCounter.getAndIncrement()
        val cbw = ByteBuffer.allocate(31).order(ByteOrder.LITTLE_ENDIAN)
        cbw.putInt(CBW_SIGNATURE).putInt(tag).putInt(expectedInBytes)
        cbw.put(0x80.toByte()).put(0).put(cdb.size.toByte()).put(cdb)
        bulkOutExact(cbw.array())

        val data = ByteArray(expectedInBytes)
        bulkInExact(data)
        val cswBytes = ByteArray(13)
        bulkInExact(cswBytes)
        val csw = ByteBuffer.wrap(cswBytes).order(ByteOrder.LITTLE_ENDIAN)
        val signature = csw.int
        val returnedTag = csw.int
        val residue = csw.int
        val status = csw.get().toInt() and 0xFF
        if (signature != CSW_SIGNATURE) throw IOException("BOT CSW 签名无效")
        if (returnedTag != tag) throw IOException("BOT CSW Tag 不匹配")
        if (residue != 0) throw IOException("USB 读取未完成，Residue=$residue")
        if (status != 0) throw IOException("SCSI 命令失败，CSW Status=$status")
        return data
    }

    private fun bulkOutExact(bytes: ByteArray) {
        val n = connection.bulkTransfer(bulkOut, bytes, bytes.size, TIMEOUT_MS)
        if (n != bytes.size) throw IOException("USB Bulk-OUT 失败：$n/${bytes.size}")
    }

    private fun bulkInExact(bytes: ByteArray) {
        var offset = 0
        while (offset < bytes.size) {
            val length = minOf(USB_CHUNK, bytes.size - offset)
            val chunk = ByteArray(length)
            val n = connection.bulkTransfer(bulkIn, chunk, length, TIMEOUT_MS)
            if (n <= 0) throw IOException("USB Bulk-IN 失败：$n")
            System.arraycopy(chunk, 0, bytes, offset, n)
            offset += n
            if (n < length && offset < bytes.size) throw IOException("USB Bulk-IN 短传输：$offset/${bytes.size}")
        }
    }

    private fun checkOpen() { if (closed) throw IOException("USB BOT 会话已关闭") }

    override fun close() {
        if (!closed) {
            closed = true
            try { connection.releaseInterface(intf) } catch (_: Exception) { }
            connection.close()
        }
    }

    companion object {
        private const val CBW_SIGNATURE = 0x43425355
        private const val CSW_SIGNATURE = 0x53425355
        private const val TIMEOUT_MS = 5000
        private const val USB_CHUNK = 16 * 1024
        private const val MAX_TRANSFER = 1024 * 1024

        @Throws(IOException::class)
        fun open(connection: UsbDeviceConnection, intf: UsbInterface): UsbMassStorageBot {
            if (intf.interfaceClass != UsbConstants.USB_CLASS_MASS_STORAGE ||
                intf.interfaceSubclass != 0x06 || intf.interfaceProtocol != 0x50) {
                throw IOException("仅支持 SCSI Transparent / Bulk-Only Transport 接口")
            }
            var input: UsbEndpoint? = null
            var output: UsbEndpoint? = null
            for (i in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(i)
                if (ep.type != UsbConstants.USB_ENDPOINT_XFER_BULK) continue
                if (ep.direction == UsbConstants.USB_DIR_IN) input = ep
                if (ep.direction == UsbConstants.USB_DIR_OUT) output = ep
            }
            val inEp = input ?: throw IOException("缺少 Bulk-IN 端点")
            val outEp = output ?: throw IOException("缺少 Bulk-OUT 端点")
            if (!connection.claimInterface(intf, true)) throw IOException("无法独占 USB 存储接口")
            return UsbMassStorageBot(connection, intf, inEp, outEp)
        }

        private fun ascii(bytes: ByteArray, offset: Int, length: Int) =
            String(bytes, offset, length, Charsets.US_ASCII).trim()

        private fun putIntBigEndian(a: ByteArray, offset: Int, value: Int) {
            a[offset] = (value ushr 24).toByte()
            a[offset + 1] = (value ushr 16).toByte()
            a[offset + 2] = (value ushr 8).toByte()
            a[offset + 3] = value.toByte()
        }
    }
}
