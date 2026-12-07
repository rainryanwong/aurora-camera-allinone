# Aurora Camera All in One

适用于 Xiaomi 14 Ultra（aurora）的 6.8 相机移植模块。当前版本 **3.0.28**，内置原厂相机 **6.8.002230.0** 和 **CameraCompat 0.4.12**。

## 下载与安装

1. 确认手机运行 Android 16 或更高版本、澎湃 OS 3.0 或更高版本。推荐澎湃 OS 3.0.308.0 或 4.0.2.0，以及官方「相册编辑」2.11.10.0.3。
2. 启用 LSPosed 或 Vector。在 KernelSU、Magisk 或 APatch 中刷入 [3.0.28 完整安装包](https://github.com/rainryanwong/aurora-camera-allinone/releases/download/v3.0.28/camera68_aurora_allinone_v3.0.28_Stock2230.zip)，优先推荐 KernelSU。
3. 安装器自动安装原包适配、徕卡一瞬 M3 保存桥和实况运镜，并配置作用域。安装成功后重启手机。详细的兼容说明和冲突排查见模块 WebUI 的「常见问题」。

## 本版功能

- 在支持相应选项的模式中同时开启 50MP 和动态照片。普通拍照已验证 6144×8192 的原图和 1080×1440 的动态视频。
- 在「相机设置 → 通用 → 保留相机状态 → 光圈挡位」中，可为支持的模式分别设置主摄默认光圈。
- WebUI 更新了使用说明、触摸反馈和常见问题动效。从挂载管理返回运行诊断后，再返回即可退出。

## 源码与构建

相机适配组件入口为 `build_lsp.py`，实况运镜为 `live-motion/build.py`，M3 保存桥位于 `m3-save-editor/`。运行脚本位于 `module-runtime/`，管理页面位于 `webroot/`。构建需准备脚本中对应版本的 Android SDK、NDK、JDK、原厂输入及自己的签名凭据。

本版整包采用增量组装。`package_328_stock2230.py` 从本地 `release/` 读取 3.0.27 完整包并写入本版 WebUI。安装时直接使用 Release 下以 `camera68_` 开头的 ZIP。
