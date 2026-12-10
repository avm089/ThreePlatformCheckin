package com.example.usbformat

/**
 * Safety gate for a future whole-device formatter.
 *
 * This class intentionally performs NO USB I/O and writes NO sectors.
 * A real formatter must not be connected until BOT/SCSI transport,
 * partition-table generation, exFAT formatting, read-back verification,
 * and physical-device tests have all passed.
 */
data class WholeDeviceTarget(
    val deviceName: String,
    val vendorId: Int,
    val productId: Int,
    val capacityBytes: Long,
    val logicalBlockSize: Int,
    val usbSessionId: Int,
    val isMassStorage: Boolean,
    val isConnected: Boolean,
    val systemMounted: Boolean
)

sealed class FormatGateResult {
    data class Rejected(val reason: String) : FormatGateResult()
    data class ConfirmationRequired(
        val summary: String,
        val confirmationPhrase: String = "ERASE"
    ) : FormatGateResult()
}

/**
 * Validates only the preconditions that can be established by the caller.
 * It is not proof of exclusive block-device access and never authorizes writes.
 */
object WholeDeviceFormatGate {
    fun inspect(
        target: WholeDeviceTarget?,
        visibleUsbDeviceCount: Int,
        typedConfirmation: String
    ): FormatGateResult {
        if (target == null) return FormatGateResult.Rejected("没有选中 USB 设备。")
        if (visibleUsbDeviceCount != 1) {
            return FormatGateResult.Rejected("检测到多个或不明确的 USB 设备，拒绝整盘操作。")
        }
        if (!target.isConnected) return FormatGateResult.Rejected("USB 设备已断开，请重新连接。")
        if (!target.isMassStorage) return FormatGateResult.Rejected("目标不是 USB 大容量存储设备。")
        if (target.systemMounted) {
            return FormatGateResult.Rejected("系统仍挂载该设备。必须先安全卸载并证明独占访问。")
        }
        if (target.capacityBytes <= 0L) return FormatGateResult.Rejected("无法可靠读取设备容量。")
        if (target.logicalBlockSize !in setOf(512, 1024, 2048, 4096)) {
            return FormatGateResult.Rejected("逻辑扇区大小未知或不受支持。")
        }
        if (target.deviceName.isBlank() || target.usbSessionId < 0) {
            return FormatGateResult.Rejected("设备身份信息不完整。")
        }

        val summary = buildString {
            append("目标：${target.deviceName}\n")
            append("VID:PID：%04X:%04X\n".format(target.vendorId, target.productId))
            append("容量：${target.capacityBytes} bytes\n")
            append("逻辑扇区：${target.logicalBlockSize} bytes\n")
            append("会话设备 ID：${target.usbSessionId}\n\n")
            append("整盘重建会清除整个 U 盘，包括 VeraCrypt 加密结构和全部文件。")
        }

        if (typedConfirmation != "ERASE") {
            return FormatGateResult.ConfirmationRequired(summary)
        }

        // Deliberately stop here. Preconditions alone do not establish safe
        // exclusive block access; no destructive action is authorized.
        return FormatGateResult.Rejected(
            "安全检查已通过，但当前版本尚未集成经过验证的 USB 块设备写入器；没有写入任何数据。"
        )
    }
}
