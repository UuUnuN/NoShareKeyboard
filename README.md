# 禁享输入法 · NoShare Keyboard

Android 10 及以上的离线输入法。用 Kotlin 和 Android 原生 `InputMethodService` 实现，中文支持万象拼音、小鹤双拼、九宫格、五笔 86 和笔画。安装包自带词库和语法模型，无需联网激活。

**[下载 v0.5.0 APK](https://github.com/UuUnuN/NoShareKeyboard/releases/download/v0.5.0/NoShareKeyboard-0.5.0.apk)**　·　[完整源码包](https://github.com/UuUnuN/NoShareKeyboard/releases/download/v0.5.0/NoShareKeyboard-0.5.0-source.zip)　·　[更新日志](CHANGELOG.md)　·　[功能对照与实测](docs/FEATURES.md)　·　[隐私说明](PRIVACY.md)

> **安装前请留出空间。** 测试版 APK 约 393 MB。首次启用万象还会在应用私有目录展开约 456 MB 资源。校验期间可以继续用基础拼音。关闭万象不会自动删除这些文件。

<p align="center">
  <img src="docs/v05/rime.png" width="30%" alt="输入连续拼音，首选为我想去北京">
  <img src="docs/v05/layouts.png" width="30%" alt="布局与快捷工具面板">
  <img src="docs/v05/t9.png" width="30%" alt="九宫格输入 64426 得到你好">
</p>

## 安装和启用

1. 在 [Releases](https://github.com/UuUnuN/NoShareKeyboard/releases) 下载以 `.apk` 结尾的附件。需要校验时，和同一版本的 `SHA256SUMS` 文件比对。
2. 安装并打开「禁享输入法」。点击「启用输入法」，在 Android 系统设置中开启它。
3. 返回首页，点「切换输入法」，选择「禁享输入法」。在试打区输入 `nihao`，点「你好」或按空格确认。
4. 在「键盘设置 → 中文输入引擎」查看万象加载状态。设备存储不足或想使用基础拼音时，可关闭该开关。

当前提供的是测试证书签名的 prototype 包。v0.5.0 与本项目 v0.4.0 签名一致。自编译包的证书通常不同，切换签名前请先备份需要的自定义词和设置。卸载会清除本地应用数据，备份不含快捷短语和学习次数。

## 常用操作

| 目的 | 操作 |
| --- | --- |
| 换中文布局 | 点工具栏键盘图标。长按同一图标打开系统输入法选择器 |
| 输入汉字 | 全拼 `nihao`、简拼 `nh`、小鹤 `nihc`、九宫格 `64426` 都可以输入「你好」 |
| 选词或改拼音 | 横向滑动候选或点箭头展开。点 × 清空本次编码，点编码提交原文，长按汉字候选查看读音 |
| 输入英文 | 点中/英键。默认直接输入，点补全词只追加后缀。开启拼写辅助后先预编辑，按空格保留原拼写 |
| 移动光标 | 按住空格横滑，松手不会插入空格。设置中可选上下滑动 |
| 编辑文字 | 点光标图标，使用逐词移动、扩选、复制、粘贴、撤销。可用操作取决于目标编辑器 |
| 快速输入 | 长按字母输入键帽上的数字或符号，长按 123 打开大号数字键盘，长按逗号或句号输入成对符号 |
| 常用短语和表情 | 点书本管理短语，点笑脸选 Emoji，长按表情收藏。空闲时长按回车打开工具 |
| 备份 | 在设置中分别导出设置、自定义词库。文件是明文 JSON，请选择可信的本地目录 |

更多示例见[模拟器截图](docs/v05)和[历版验收记录](docs/验收记录.md)。

## 离线与隐私

- v0.5.0 的 APK 没有声明应用权限，包括网络权限。输入法服务由 Android 的 `BIND_INPUT_METHOD` 保护。
- 未确认的拼音留在键盘内。确认后通过系统输入接口交给当前应用。键盘不主动读取剪贴板，不保存聊天原文。
- 本地词频学习默认关闭。用户开启后，仅为可学习的候选累计编号和次数。系统标记的密码框关闭拼音和学习。详见[数据处理边界](PRIVACY.md)。

## 从源码构建

项目包名为 `com.noshare.keyboard`。使用 Android SDK Platform 35、Build Tools 34.0.0 和 JDK 17 或 21。Gradle Wrapper 8.9、AGP 8.7.3、Kotlin 2.1.0。已包含 arm64-v8a、armeabi-v7a、x86、x86_64 的 JNI 库。

**最简单的方式**是下载上方的完整源码包，解压后用 Android Studio 打开含 `settings.gradle.kts` 的目录。GitHub 自动生成的 Source code 压缩包可能只带大文件指针。

使用 Git 克隆时，先安装 [Git LFS](https://git-lfs.com/)。

```bash
git lfs install
git clone https://github.com/UuUnuN/NoShareKeyboard.git
cd NoShareKeyboard
git lfs pull
git lfs fsck
```

检查 `app/src/main/assets/wanxiang` 中的模型与索引是否完整，预期大小和 SHA-256 见 [manifest.txt](app/src/main/assets/wanxiang/manifest.txt)。若下载受限，请使用 Releases 中的完整源码包。

```powershell
# Windows PowerShell
.\gradlew.bat testPrototypeUnitTest lintPrototype assemblePrototype
```

```bash
# Linux / macOS
./gradlew testPrototypeUnitTest lintPrototype assemblePrototype
```

产物位于 `app/build/outputs/apk/prototype/app-prototype.apk`。首次构建可能需要下载 Gradle 和编译依赖。普通构建无需重新编译词库或安装 NDK。

| 路径 | 内容 |
| --- | --- |
| [Kotlin 代码](app/src/main/java/com/noshare/keyboard) | 输入法服务、键盘、输入会话、词库、设置和备份 |
| [原生桥接](app/src/main/cpp) · [预编译库](app/src/main/jniLibs) | librime 和 Octagram 的 JNI 接口 |
| [本地资源](app/src/main/assets) | 拼音索引、语法模型、英文词表、额外布局及许可 |
| [构建脚本](tools) · [引擎维护文档](docs/RIME.md) | 重新生成词表、模型配置和原生库 |
| [测试代码](app/src/test/java/com/noshare/keyboard) | 拼音、英文、隐私隔离、布局和手势测试 |

## 验证范围

v0.5.0 通过 66 项 JVM 测试、Android Lint、APK 签名校验和 ZIP 对齐检查。在 Android 10 x86_64 模拟器的短信草稿中试打，未发送消息。实体手机、微信、QQ、第三方浏览器和游戏仍需验证。[逐项查看 229 条需求](docs/FEATURES.md)。

## 来源与许可

感谢 [Rime](https://github.com/rime/librime)、[万象拼音](https://github.com/amzxyz/rime-wanxiang)、[万象数据](https://github.com/amzxyz/rime-wanxiang-data) 和各词库维护者。万象 Pure 18.4.0 及简体语法模型的来源和改动见 [RIME-NOTICE](app/src/main/assets/RIME-NOTICE.txt)，其他资源见 [NOTICE](app/src/main/assets/NOTICE.txt) 和 [MODES-NOTICE](app/src/main/assets/MODES-NOTICE.txt)。

第三方代码与数据分别适用各自许可。项目原创代码尚未指定统一的开源许可证。
