# Aurora Camera All in One

小米 14 Ultra（aurora）相机与相册适配。2.1.37（20138）使用 6.8.001770.0 相机、CameraCompat 0.3.24、LiveMotion 0.5.5 和 M3 保存桥 0.5。支持 Android 16 及以上、澎湃 OS 3.0 及以上。运行组件按各自的依赖适配。[完整安装包和源码](https://github.com/rainryanwong/aurora-camera-allinone/releases/tag/v2.1.37)

## 本版适配

- 保留 OS 3 主摄原色文件，在 OS 4 上跟随原厂第三方 HLG 预览的明暗调校。14 Ultra 的 OS 4.0.2.0 已实拍核对主摄原色 1×、2×。第三方 HLG 预览的可见画质差别仍待专项对照。
- 固定 HDR 基于当机原库生成修改副本。OS 4 同场景“自动 → 固定开启 → 自动”首张依次走降噪、多曝光 HDR、降噪。五份 OS 3 原库的生成结果与旧版一致。
- 新徕卡经典适配 OS 4 底层接口并保留快速开关，已在四颗后摄、六个常用倍率和四个数码倍率核对带框水印及滤镜成片。

## 源码与构建

CameraCompat 的实际构建入口为 `build_lsp.py`，实况运镜为 `live-motion/build.py`。使用 JDK 21、Android SDK 37、build-tools 37.0.0 和脚本指定的 NDK。配置自己的签名库及环境变量 `AURORA_LSP_KEYSTORE`、`AURORA_LSP_KEY_ALIAS`、`AURORA_LSP_KS_PASS`、`AURORA_LSP_KEY_PASS`。

`classic-native/` 含新徕卡经典七个原生组件的 C++ 源码，`installer/classic-prepare/` 含三库补丁生成的 Java 源码，`m3-save-editor/` 为 M3 保存桥的 apktool 工程。最终启动和挂载脚本在 `module-runtime/`，管理页面在 `webroot/`。

完整包为增量组装。末次打包入口 `package_module352.py` 以 2.1.36 完整包及两代原厂主摄调色文件为输入。历史脚本使用原开发机上的路径，重建时需提供对应的原厂文件、前版基包和工具链。发布附件中的安装包可直接使用。
