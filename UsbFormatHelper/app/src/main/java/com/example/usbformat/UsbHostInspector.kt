package com.example.usbformat

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import java.util.Locale

/**
 * Read-only USB descriptor inspection.
 *
 * This deliberately does not call UsbManager.openDevice(), claim interfaces,
 * send SCSI commands, or write sectors. Android may already own/mount a USB
 * mass-storage interface, and raw writes require a separately reviewed,
 * device-safe implementation.
 */
object UsbHostInspector {
    fun describe(context: Context): String {
        val manager = context.getSystemService(Context.USB_SERVICE) as UsbManager
        val devices = manager.deviceList.values.sortedWith(
            compareBy({ it.vendorId }, { it.productId }, { it.deviceId })
        )
        if (devices.isEmpty()) {
            return "USB Host：当前没有枚举到 USB 设备。\n请检查 OTG 开关、转接头和供电。"
        }

        return buildString {
            append("USB Host：检测到 ${devices.size} 个 USB 设备\n")
            devices.forEachIndexed { index, device ->
                val hasMassStorage = (0 until device.interfaceCount).any { i ->
                    device.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                }
                append("\n设备 ${index + 1}：${device.deviceName}\n")
                append("VID:PID：${device.vendorId.toString(16).uppercase(Locale.US).padStart(4, '0')}:${device.productId.toString(16).uppercase(Locale.US).padStart(4, '0')}\n")
                append("设备 ID：${device.deviceId}\n")
                append("接口数量：${device.interfaceCount}\n")
                append("大容量存储接口：${if (hasMassStorage) "发现" else "未发现"}\n")
                for (i in 0 until device.interfaceCount) {
                    val intf = device.getInterface(i)
                    append("  接口 ${i + 1}：class=${intf.interfaceClass}, subclass=${intf.interfaceSubclass}, protocol=${intf.interfaceProtocol}, endpoints=${intf.endpointCount}\n")
                }
            }
            append("\n只读探测：未打开设备、未占用接口、未发送写命令，也未修改 U 盘数据。")
        }
    }
}
