# 万象拼音离线引擎

默认启用。设置 → 中文输入引擎 → 万象拼音 · Rime 可切回基础拼音。英文、数字、Emoji 和键盘界面仍由 Kotlin 处理。应用不联网，所有资源都在 app/src/main 中。工程直接使用四个 jniLibs 库，普通 Gradle 构建无需安装 NDK 或在线下载词库。

## 加载和隐私

- 运行时使用 librime 1.16.1、Octagram、万象 Pure 18.4.0 的七张词表、全拼规则和简体 LTS 模型。保留 Pure 的拼写转换和语法参数，增加首字母简拼，精简为仅处理小写拉丁拼音的方案。未启用 Rime 用户词典、自动造词、同步、扩展脚本和繁简转换。
- 原始资源共约 456 MB。首次启用时，后台线程把校验过的文件原子写到应用私有 noBackupFilesDir/rime。此副本额外占约 456 MB，和最终安装包大小是两个数字。关闭开关后保留文件。应用进程重启后首次使用会重新核验摘要。资源校验或初始化失败时基础拼音仍可用。原生库崩溃不在 Kotlin 异常捕获范围内。
- 主线程先显示离线基础候选。后台只查询当前拼音，每次查询完清空 Rime 组合。输入改变时撤销待处理请求，忽略迟到结果。触摸候选栏或展开候选时冻结当前列表。完整短词、个人词以及较强的前缀命中有排序保护。仅有部分编码命中的 Rime 候选不整串上屏。已存在的词沿用原词频 ID，整句和新生成的结果不记录。密码框不提交查询。
- 构建物的上游来源、改动说明和许可证见 app/src/main/assets/RIME-NOTICE.txt。第三方预编译静态库的摘要在 tools/rime-libs.json 中。

## 维护者重建说明

1. 使用 Python 3.11，在项目根目录运行 `python tools/build_rime.py <静态库缓存目录>`。设置 ANDROID_NDK_HOME 指向 r27d。缺失的静态库从锁定的 fcitx5-android/prebuilt 提交获取。仅链接 librime 及其必要依赖和语法模块。JNI 头文件对应同一提交的 librime/arm64-v8a/include/rime_api.h。链接时最大页大小为 16384 字节。
2. 准备 [万象 Pure 18.4.0](https://github.com/amzxyz/rime-wanxiang/releases) 的 rime-wanxiang-pure.zip 和 [LTS 简体模型](https://github.com/amzxyz/rime-wanxiang-data/releases/tag/LTS)。将 [librime 1.16.1 Windows x64 MSVC](https://github.com/rime/librime/releases/tag/1.16.1) 的 dist/bin 与 dist/lib 加入 PATH。运行 `python tools/wanxiang.py rime-wanxiang-pure.zip wanxiang-lts-zh-hans.gram`。更换资源版本前复核 SHA-256 和上游许可。重建时部署时间戳会变化。
3. `gradlew.bat --offline testPrototypeUnitTest lintPrototype mergePrototypeAssets mergePrototypeNativeLibs` 不生成 APK。

## 验证范围

tools/RimeCheck.java 用于 Android 10 x86_64 模拟器上的独立调用验证。将 prototype 的 Session、Panel、QuickSymbols、Personal、CustomWord、Dictionary、EnglishWords、Candidate、Match、NativeRime 及内部类和测试类、Kotlin stdlib 2.1.0 用 D8 转成 classes.dex。把它与 libnoshare_rime.so、lexicon.bin 放到测试模拟器 /data/local/tmp，下设 test16 目录存放完整 wanxiang 资源。在该目录执行下述命令。

```sh
CLASSPATH=/data/local/tmp/classes.dex app_process -Djava.library.path=/data/local/tmp /data/local/tmp RimeCheck
```

检查 19 组输入在前六项或拼音原文中的命中，包括 15 组初始验收用例。还验证了截短的本地 prism 索引会从完整资源恢复。本节仅描述原生独立测试。0.5.0 安装与交互验证见 FEATURES.md。
