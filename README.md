# Aurora Camera All in One

[![License: MITNC-1.0](https://img.shields.io/badge/License-MITNC--1.0-red.svg)](LICENSE)

适用于 Xiaomi 14 Ultra（aurora）的 6.8 相机移植模块。当前版本 **3.0.33**，内置原厂相机 **6.8.002230.0** 和 **CameraCompat 0.4.18**。

## 下载与安装

1. 确认手机运行 Android 16 或更高版本、澎湃 OS 3.0 或更高版本。推荐澎湃 OS 3.0.308.0 或 4.0.2.0，以及官方「相册编辑」2.11.10.0.3。
2. 启用 LSPosed 或 Vector。在 KernelSU、Magisk 或 APatch 中刷入 [3.0.33 完整安装包](https://github.com/rainryanwong/aurora-camera-allinone/releases/download/v3.0.33/camera68_aurora_allinone_v3.0.33_Stock2230.zip)，优先推荐 KernelSU。
3. 安装器自动安装原包适配、徕卡一瞬 M3 保存桥和实况运镜，并配置作用域。安装成功后重启手机。详细的兼容说明和冲突排查见模块 WebUI 的「常见问题」。

## 自 3.0.28 以来的更新

- 修复微电影「多摄同开」双拼时两路防抖不一致的问题。主摄、3.2× 长焦和 5× 长焦两两组合时，两路均可开启光学防抖；10× 共用 5× 长焦。
- 修复新徕卡经典照片在相册中无法移除水印、换样式时水印叠加的问题。相册编辑可选用相机同款水印机型，调整了 14 Ultra 与 Ti 字标的间距。
- 恢复微电影「多摄同开」的双拼和同录，优化六格布局。实验室可开启真实长焦录制，六格中的长焦预览仍为主摄裁切。
- 相册编辑「人像」分组首位新增「人像留色」，支持调色盘和保存。
- 完善相机设置备份与恢复，照片和视频水印跟随实际存储位置，统一导入与导出限制。

## 源码与构建

相机适配组件入口为 `build_lsp.py`，实况运镜为 `live-motion/build.py`，M3 保存桥位于 `m3-save-editor/`。运行脚本位于 `module-runtime/`，管理页面位于 `webroot/`。构建需准备脚本中对应版本的 Android SDK、NDK、JDK、原厂输入及自己的签名凭据。

本版整包采用增量组装。`package_333_stock2230.py` 从本地 `release/` 读取 3.0.32 整包与 CameraCompat 0.4.18。刷机请下载 Release 下以 `camera68_` 开头的 ZIP。

## 许可协议

本项目原创代码、脚本与文档采用 [MIT + NO CLAUDE License (MITNC-1.0)](LICENSE) 协议发布（基于 [the-shop/mitnc](https://github.com/the-shop/mitnc)）；仓库中涉及的原厂文件或第三方参考组件仍保留其原有版权与许可。
