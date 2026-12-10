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


## 下一阶段：真正的无 Root OTG 格式化引擎（开发依据）

已确认：无 Root 并不意味着绝对不能格式化 USB U 盘。Android USB Host API 允许应用在用户授权后打开 USB 设备、申请接口并通过 bulk endpoint 传输数据；用户态 USB Mass Storage Bulk-Only Transport（BOT）驱动可以发送 SCSI 命令并访问设备逻辑块。Android 官方接口说明见：
- https://developer.android.com/develop/connectivity/usb/host
- https://developer.android.com/reference/android/hardware/usb/UsbDeviceConnection

可复用的开源技术参考：
- QuickUSB（MIT）：https://github.com/Yebohan1/QuickUSB 。项目说明其实现了无 Root USB BOT/SCSI、MBR/GPT、FAT32 和 exFAT 格式化；其 NTFS 支持仅标为实验性基础结构，不能视为生产级 NTFS 格式化。
- OTGMaster（GPL-3.0-or-later）：https://github.com/moylali/OTGMaster 。包含 libexfat 和 libntfs-3g 相关组件，可作为 NTFS/exFAT native formatter 的研究参考；移植时必须遵守 GPL 及各组件许可证，并验证底层块设备接口是否能适配 USB BOT。

### 必须分阶段实现与验收

1. USB BOT 传输层：用户授权、接口和端点匹配、CBW/CSW、SCSI TEST UNIT READY、READ CAPACITY、READ(10/16)、WRITE(10/16)、错误恢复与安全卸载。
2. 只读设备验证：读取容量、逻辑扇区大小、MBR/GPT 和分区边界；必须拒绝手机内部存储、复合设备不匹配接口和无法唯一确认的目标。
3. FAT32 格式化：分区表写入、BPB/FSInfo/FAT 初始化、根目录初始化、缓存刷新和重新读取验证。
4. exFAT 格式化：主/备引导区、校验和、FAT、Allocation Bitmap、Up-case Table、根目录和卷标；不能使用缺少关键元数据的简化实现。
5. NTFS 格式化：使用经验证的 NTFS formatter（例如评估 libntfs-3g mkntfs），创建完整引导扇区、MFT/MFTMirr、$Bitmap、$LogFile、$Volume、$AttrDef、$UpCase、根目录等必要元数据，并在 Windows/Linux 兼容性测试后才开放。
6. 真实介质验收：至少覆盖不同 USB 控制器、512/4096 逻辑扇区、不同容量；格式化后重新枚举并由独立实现验证，断电/拔出失败路径也必须测试。

**当前项目尚未实现以上写入引擎。** 现有 USB Host 检测是只读描述符枚举；不得把它称为格式化能力。任何写入引擎未通过真实 U 盘测试前，格式化操作必须保持禁用。格式化是破坏性操作，必须备份并要求用户确认准确的设备型号、容量和唯一设备标识。


## 已固定的无 Root 三格式引擎参考源码

本分支已添加 Git submodule：`UsbFormatHelper/vendor/OTGMaster`，固定到上游提交 `aa414f7dafe433aa7119bd0e97c21689686ddab8`。

上游项目： https://github.com/moylali/OTGMaster

该项目 README 声明通过 Android USB Host + 用户态 USB Mass Storage 读取/写入原始扇区，无需 Root，并支持 FAT32、exFAT、NTFS 分区格式化。其 NTFS/exFAT 引擎使用 GPL-2.0-or-later 组件，项目整体为 GPL-3.0-or-later。集成、分发或合并 APK 前必须遵守 GPL 许可要求，保留版权/许可证、提供对应源代码和修改内容；不得把上游代码当作本项目原创或以闭源方式重新分发。

克隆本仓库后执行：
```bash
git submodule update --init --recursive
```

**重要：固定上游源码不等于已经集成进当前 APK。** 当前 Android app 仍是原有检测 UI；尚未完成 OTGMaster 模块的 Gradle/NDK 构建接入、权限/设备选择 UI 适配、文件系统引擎调用、安全格式化确认和真机测试。当前版本仍不得宣称能格式化 U 盘。尤其需要先审查上游实现、许可证和设备兼容性，再启用任何破坏性写入功能。



## OTGMaster 三格式格式化能力核对（重要更新）

已核对上游当前 README：OTGMaster 明确列出可格式化分区为 FAT32、exFAT、ext4、NTFS；它通过 Android USB Host 权限和用户态 USB Mass Storage adapter 读取/写入原始扇区，不需要 Root。它的格式化流程要求用户输入 `ERASE`，默认覆盖分区全部扇区，也提供 Quick 模式只写文件系统结构。详见 https://github.com/moylali/OTGMaster 。

本仓库现已将 OTGMaster 固定为 Git 子模块，并新增 CI 独立构建任务，分别构建：
- 当前 UsbFormatHelper APK（设备检测工具）
- OTGMaster 上游独立参考 APK（具备上游所声明的格式化功能）

**这两个 APK 目前是分开构建，不是已经合并成一个 APK。** OTGMaster 的格式化能力不应误写成当前 UsbFormatHelper 已有能力。先让 CI 成功构建独立上游 APK，并在手机 + 测试 U 盘上验证 FAT32、exFAT、NTFS，再评估将上游模块并入单一应用。分发时遵守 OTGMaster 的 GPL-3.0-or-later 和各原生组件许可证。
