package com.example.usbformat

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var details: TextView
    private lateinit var selectedFolder: TextView
    private lateinit var formatSpinner: Spinner
    private lateinit var volumeSpinner: Spinner
    private var mountedVolumes: List<StorageVolume> = emptyList()
    private var selectedVolume: StorageVolume? = null
    private var savedTreeUri: Uri? = null
    private var receiverRegistered = false
    private var updatingVolumeSpinner = false
    private val pickUsbTree = 4102

    private val storageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            status.postDelayed({ if (!isFinishing) refreshVolumes() }, 900)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        restoreFolderGrant()
        refreshVolumes()
    }

    override fun onResume() {
        super.onResume()
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_MEDIA_MOUNTED)
                addAction(Intent.ACTION_MEDIA_UNMOUNTED)
                addAction(Intent.ACTION_MEDIA_EJECT)
                addAction(Intent.ACTION_MEDIA_REMOVED)
                addDataScheme("file")
            }
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(storageReceiver, filter, Context.RECEIVER_EXPORTED)
            else @Suppress("DEPRECATION") registerReceiver(storageReceiver, filter)
            receiverRegistered = true
        }
        if (::status.isInitialized) refreshVolumes()
    }

    override fun onPause() {
        if (receiverRegistered) {
            unregisterReceiver(storageReceiver)
            receiverRegistered = false
        }
        super.onPause()
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(28))
            setBackgroundColor(0xFF0B1220.toInt())
        }
        val title = TextView(this).apply {
            text = "U盘格式化助手"
            textSize = 26f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER_VERTICAL
        }
        val subtitle = TextView(this).apply {
            text = "USB OTG · 自动检测 · 存储管理"
            textSize = 13f
            setTextColor(0xFF9AA9BD.toInt())
            setPadding(0, dp(7), 0, dp(20))
        }
        status = TextView(this).apply {
            text = "正在检测外接存储…"
            textSize = 17f
            setTextColor(0xFF45D6B5.toInt())
            setPadding(dp(16), dp(18), dp(16), dp(18))
            setBackgroundColor(0xFF152235.toInt())
        }
        details = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFFD5DFEC.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
            setBackgroundColor(0xFF111C2D.toInt())
        }
        val volumeTitle = label("选择外接 U 盘")
        volumeSpinner = Spinner(this).apply {
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (!updatingVolumeSpinner && position in mountedVolumes.indices) {
                        selectedVolume = mountedVolumes[position]
                        renderSelectedVolume()
                    }
                }
            }
        }
        selectedFolder = TextView(this).apply {
            text = "已授权目录：尚未选择"
            textSize = 12f
            setTextColor(0xFF9AA9BD.toInt())
            setPadding(0, dp(12), 0, dp(4))
        }
        val formatTitle = label("目标文件系统（兼容性预览，暂不执行写入）")
        formatSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item,
                listOf("exFAT — 支持大于 4GB 的单文件", "FAT32 — 兼容性广，单文件上限约 4GB", "NTFS — Windows 常用格式"))
        }
        val openButton = makeButton("选择 U 盘目录 / 授权访问") { openUsbPicker() }
        val refreshButton = makeButton("立即重新检测") { refreshVolumes() }
        val formatButton = makeButton("格式化能力与安全限制") { showFormatNotice() }
        val settingsButton = makeButton("打开系统存储设置") { openStorageSettings() }
        val ejectButton = makeButton("安全弹出指南") { showEjectNotice() }
        val foot = TextView(this).apply {
            text = "安全提醒：格式化会永久清空数据。普通 Android 应用没有通用的 U 盘底层格式化权限。本工具不会删除文件来冒充格式化，也不会伪造成功结果。"
            textSize = 12f
            setTextColor(0xFFFFC879.toInt())
            setPadding(0, dp(18), 0, 0)
        }
        listOf(title, subtitle, status, details, volumeTitle, volumeSpinner, selectedFolder,
            formatTitle, formatSpinner, openButton, refreshButton, formatButton, settingsButton, ejectButton, foot).forEach { view ->
            val height = if (view == formatSpinner || view == volumeSpinner) dp(52) else LinearLayout.LayoutParams.WRAP_CONTENT
            val lp = LinearLayout.LayoutParams(-1, height)
            if (view is Button) lp.topMargin = dp(9)
            if (view == details) lp.topMargin = dp(10)
            root.addView(view, lp)
        }
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 15f
        setTextColor(0xFFFFFFFF.toInt())
        setPadding(0, dp(20), 0, dp(8))
    }

    private fun makeButton(caption: String, action: () -> Unit): Button = Button(this).apply {
        text = caption
        isAllCaps = false
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0xFF176B66.toInt())
        setOnClickListener { action() }
    }

    private fun openUsbPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        try { startActivityForResult(intent, pickUsbTree) }
        catch (_: Exception) { toast("当前设备没有可用的系统文件选择器") }
    }

    @Deprecated("Deprecated by platform; retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickUsbTree && resultCode == RESULT_OK && data?.data != null) {
            val uri = data.data!!
            val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            try {
                contentResolver.takePersistableUriPermission(uri, flags)
                savedTreeUri = uri
                getSharedPreferences("usb_format_helper", MODE_PRIVATE).edit().putString("tree_uri", uri.toString()).apply()
                selectedFolder.text = "已授权目录：${documentName(uri)}"
                toast("已取得目录访问授权")
            } catch (e: Exception) {
                toast("授权未能保存：${e.localizedMessage ?: "未知错误"}")
            }
        }
    }

    private fun restoreFolderGrant() {
        val raw = getSharedPreferences("usb_format_helper", MODE_PRIVATE).getString("tree_uri", null) ?: return
        try {
            val uri = Uri.parse(raw)
            val granted = contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            if (granted) {
                savedTreeUri = uri
                selectedFolder.text = "已授权目录：${documentName(uri)}"
            } else {
                getSharedPreferences("usb_format_helper", MODE_PRIVATE).edit().remove("tree_uri").apply()
            }
        } catch (_: Exception) {
            getSharedPreferences("usb_format_helper", MODE_PRIVATE).edit().remove("tree_uri").apply()
        }
    }

    private fun documentName(uri: Uri): String = try {
        DocumentsContract.getTreeDocumentId(uri).substringAfterLast(':').ifBlank { "U盘根目录" }
    } catch (_: Exception) { "已选择的存储目录" }

    private fun refreshVolumes() {
        val manager = getSystemService(Context.STORAGE_SERVICE) as StorageManager
        mountedVolumes = manager.storageVolumes.filter { it.isRemovable && it.state == "mounted" }
        val oldUuid = selectedVolume?.uuid
        selectedVolume = mountedVolumes.firstOrNull { it.uuid == oldUuid } ?: mountedVolumes.firstOrNull()

        updatingVolumeSpinner = true
        val labels = mountedVolumes.mapIndexed { index, volume ->
            "${index + 1}. ${volume.getDescription(this)}${volume.uuid?.let { " · $it" } ?: ""}"
        }.ifEmpty { listOf("未检测到已挂载的 U 盘") }
        volumeSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, labels)
        val selectedIndex = mountedVolumes.indexOfFirst { it.uuid == selectedVolume?.uuid }
        if (selectedIndex >= 0) volumeSpinner.setSelection(selectedIndex)
        updatingVolumeSpinner = false

        if (mountedVolumes.isEmpty()) {
            status.text = "● 未检测到已挂载的 U 盘"
            details.text = "请通过 USB OTG 转接头连接 U 盘。插入、拔出或卸载时，本工具会自动刷新。\n\n如果已插入仍未显示，请检查手机 OTG 开关、转接头和 U 盘供电。\n\n" + UsbHostInspector.describe(this)
            return
        }
        renderSelectedVolume()
    }

    private fun renderSelectedVolume() {
        val volume = selectedVolume ?: return
        val directory = if (Build.VERSION.SDK_INT >= 30) volume.directory else null
        val total = directory?.totalSpace ?: 0L
        val free = directory?.freeSpace ?: 0L
        status.text = "● 已检测到外接存储（${mountedVolumes.size} 个）"
        details.text = buildString {
            append("名称：${volume.getDescription(this@MainActivity)}\n")
            append("状态：${volume.state}\n")
            append("卷标识：${volume.uuid ?: "系统未提供"}\n")
            append("路径：${directory?.absolutePath ?: "系统未提供"}\n")
            if (total > 0) {
                append("总容量：${formatBytes(total)}\n")
                append("可用空间：${formatBytes(free)}\n")
            } else append("容量：系统未提供\n")
            append("文件系统：系统未向普通应用提供可靠的通用查询接口\n")
            append("说明：目录授权用于文件访问，不代表获得分区或格式化权限。\n\n")
            append(UsbHostInspector.describe(this@MainActivity))
        }
    }

    private fun showFormatNotice() {
        val choice = formatSpinner.selectedItem?.toString() ?: "未选择"
        AlertDialog.Builder(this)
            .setTitle("当前版本尚不能格式化")
            .setMessage("目标格式：$choice\n\n当前版本只识别 USB 设备并读取系统已挂载卷的信息，不会写入 U 盘。Android 普通第三方 APK 没有公开、通用的外接 USB 块设备格式化接口。USB Host 描述符可见，也不代表应用拥有独占块设备访问权。\n\n要在手机上真正格式化，必须由手机厂商提供系统特权格式化服务，或设备系统明确开放可用的卸载与块设备接口。仅靠 SAF 目录授权不能创建分区或文件系统。请勿在未备份时尝试第三方底层工具。")
            .setNegativeButton("返回", null)
            .setPositiveButton("我已了解", null)
            .show()
    }

    private fun openStorageSettings() {
        val candidates = listOf(
            Intent("android.settings.MEMORY_CARD_SETTINGS"),
            Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        for (intent in candidates) {
            try { startActivity(intent); return } catch (_: Exception) { }
        }
        toast("无法打开系统存储设置")
    }

    private fun showEjectNotice() {
        AlertDialog.Builder(this)
            .setTitle("安全弹出 U 盘")
            .setMessage("1. 停止播放、复制或编辑 U 盘文件。\n2. 打开手机系统设置中的“存储”，或系统文件管理器。\n3. 找到 USB 存储并选择“弹出/卸载”（如果系统提供）。\n4. 等待系统提示可以安全移除后再拔出。\n\n不同手机菜单名称可能不同；普通应用不能在所有设备上强制卸载外接卷。")
            .setPositiveButton("打开系统设置") { _, _ -> openStorageSettings() }
            .setNegativeButton("知道了", null)
            .show()
    }

    private fun formatBytes(bytes: Long): String {
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1) String.format(Locale.getDefault(), "%.2f GB", gb)
        else String.format(Locale.getDefault(), "%.0f MB", bytes / (1024.0 * 1024.0))
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
