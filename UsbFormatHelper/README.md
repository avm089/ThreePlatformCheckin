# U盘格式化助手（Android）

Android 原生 Kotlin 工程，提供 USB OTG 外接存储检测、插拔自动刷新、多卷切换、容量展示、目录授权与安全操作指引。

## 已实现

- 监听外接存储挂载、卸载、弹出和移除事件并自动刷新。
- 检测多个已挂载的可移动卷，并可切换查看。\n- 通过 USB Host 只读枚举设备描述符，展示 VID/PID、接口类别和端点数量，识别是否存在 USB 大容量存储接口。\n- USB 描述符探测不打开设备、不占用接口、不发送 SCSI 命令、不写入扇区。
- 展示卷名称、挂载状态、系统提供的卷标识、路径、总容量和可用空间。
- 使用 Android Storage Access Framework 选择目录并申请持久读写授权。
- 应用重启后恢复仍然有效的目录授权。
- 提供 FAT32、exFAT、NTFS 目标格式说明、系统存储设置入口和安全弹出指南。
- 附带 GitHub Actions 工作流：推送代码或手动触发后构建 Debug APK，并上传为 workflow artifact。

## 重要限制

**当前版本不会执行格式化或文件系统转换（v1.3.0）。** 格式选项仅用于兼容性预览，不会写入 U 盘。 USB Host 识别目前仅为只读描述符探测，不等于已实现块设备访问。 Android 普通第三方应用没有跨厂商通用的 USB 外接卷格式化 API；SAF 目录读写授权也不等于分区/格式化权限。真正格式化需要设备厂商提供的系统特权接口、受控系统工具，或在电脑上操作。本应用不会通过删除文件模拟格式化，也不会显示虚假的成功结果。

格式化会清空数据。执行前请备份，并确认目标设备，避免误操作手机内部存储。

## 构建 APK

在 Android Studio 打开本目录，安装 Android SDK 35、JDK 17 和兼容的 Android Gradle Plugin/Kotlin 插件后运行：

```bash
gradle assembleDebug
```

APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`

也可在 GitHub Actions 页面手动运行 **Build Android APK**。成功后从该次运行的 Artifacts 下载 `usb-format-helper-debug-apk`。

## 当前技术边界

Android 的公开 USB Host API 可以枚举 USB 设备并读取接口描述符，但这不代表应用能取得已被系统存储服务管理的 U 盘块设备独占访问权。普通第三方应用也没有公开、跨厂商通用的 USB 外接卷分区/格式化 API。要实现纯手机无 Root 格式化，必须先确认具体手机系统是否提供可调用的厂商特权服务或开放的块设备接口；否则不能安全地通用实现 FAT32、exFAT、NTFS 三种格式化。NTFS 创建还需要专门的格式化实现或经许可的组件。

当前实现边界：USB Host 描述符只读枚举 + Android 已挂载卷信息读取 + SAF 目录授权。未发送 SCSI 写命令、未写分区表、未创建文件系统、未伪造成功提示。

## 实机测试

1. 在 Android 手机上开启 OTG，插入 FAT32/exFAT U盘。
2. 验证插入后自动显示已挂载，拔出后状态恢复。
3. 同时连接多个可移动卷时，验证下拉列表切换。
4. 选择 U盘目录，退出并重开应用，验证有效授权恢复。
5. 不要在含有未备份数据的 U盘上测试第三方格式化程序。
