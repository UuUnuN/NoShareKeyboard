# 禁享输入法 · NoShare Keyboard

Android 原生离线输入法，第一阶段原型 v0.1.0。包名 `com.noshare.keyboard`，最低 Android 10（API 29），目标 API 35。

## 安装和启用

1. 在 Android 手机上打开随附的 APK 完成安装。系统使用英文时应用列表显示 NoShare Keyboard。
2. 打开禁享输入法，点「启用输入法」，在系统键盘管理中打开对应开关。阅读 Android 的第三方输入法提示后自行确认。
3. 回首页点「切换输入法」，选择禁享输入法。状态卡应变成「正在使用禁享输入法」。
4. 在试打区输入 `nihao`，点「你好」或按空格。试打区聚焦后窗口开启防截屏，离开页面时清空。试打时请勿输入真实密码等敏感信息。

## 键盘操作

- 默认中文拼音。点「中 / 英」切换，点 Shift 锁定英文大写，再点恢复。长按空格或点地球图标打开系统输入法列表。
- 全拼不带声调，ü 用 v。可以试 `nihao`、`woaini`、`zhongguo`、`jinxiangshurufa`、`nv`。候选栏可横向滑动。点前缀候选后，剩下的拼音可继续选字。
- 有拼音时，空格优先提交完整匹配，无法整串匹配时提交原拼音。点拼音原文或按回车可直接提交拼音。退格先改拼音，长按连续删除。
- 没有拼音时，空格正常输入，回车按目标编辑框执行换行、搜索、完成、发送等动作。
- 「123」切到数字，「#+=」切到符号，「ABC」回字母。已标记的密码框使用直接输入，隐藏中英切换和候选。网址、邮箱默认英文，数字框默认数字。
- 在首页或键盘工具栏进入设置，选择浅色或深色、按键音效、振动和键盘高度（80% 至 125%）。默认浅色、静音、无振动、100%。反馈受系统设置和硬件影响，横屏会限制高度。

## 从源码构建

解压后在 Android Studio 打开包含 settings.gradle.kts 的 NoShareKeyboard 目录。使用 JDK 17 或 21，安装 Android SDK Platform 35 和 Build Tools 34.0.0。实测构建使用 JBR 21、Gradle 8.9、AGP 8.7.3 和 Kotlin 2.1.0。首次构建需下载工具和依赖，运行时无需联网。

Windows PowerShell 在项目根目录执行

```powershell
.\gradlew.bat testPrototypeUnitTest lintPrototype assemblePrototype
```

macOS / Linux 执行 `sh gradlew testPrototypeUnitTest lintPrototype assemblePrototype`。产物位于 `app/build/outputs/apk/prototype/app-prototype.apk`。若用 Android Studio 直接调试，可选 debug 变体。

prototype 禁用了调试，用构建机器的 Android 调试证书签名，供安装测试。源码不含密钥。更换签名不能直接覆盖安装，卸载旧版会清除四项偏好。正式发布前请用自己的长期签名构建 release 版。

## 隐私与数据边界

- 清单无 uses-permission。BIND_INPUT_METHOD 是系统绑定服务所需的调用方权限。关闭应用备份，并通过 extraction_rules 排除设置迁移。无联网、广告、统计、追踪、同步和后台采集代码。
- NoShareIme 依据 Android 提供的输入类型和编辑器动作选择布局，不索取光标前后内容或剪贴板。仅通过当前 InputConnection 提交内容、发送退格和回车、执行编辑器动作。首页通过系统接口检查本输入法的启用与选中状态。
- Session 的未提交拼音仅在内存中存在，限制为 48 个字母，输入结束或更换编辑框时清空。任何输入框都没有学习、历史记录或用户词库。密码识别依赖目标应用正确声明输入类型。
- Preferences 仅写入 dark、sound、vibration、height。用户主动提交的文字由目标应用接收，该应用自行决定如何处理。
- 本地静态词库 app/src/main/assets/pinyin.txt 包含 6,764 个单字和 698 个词组。格式为每行全拼，随后是按优先级排列、用空格分隔的候选。单字注音来自 pypinyin 0.55.0 和 pinyin-data，许可随 assets/NOTICE.txt 打包。运行时无需 Python。
- Dictionary 优先整词匹配，未命中时尝试较少分段，再显示可选前缀。常用短语以外的长句可能选错同音字，请分段选词。未做简拼、模糊音、语境联想或自动纠错。

## 验证范围

- 8 项 JUnit 测试覆盖常用词、拼音拆分、选字和删除、原样提交、中英切换、密码隔离、新输入框状态和拼音长度限制。Android Lint 检查无报告项。使用 aapt 核对最终 APK 无请求权限，apksigner 校验 v2 签名通过。
- Android 10 模拟器（1080 × 2220）验证系统键盘列表、启用、切换、首页状态、设置及深色 120% 高度。开发过程中在 AOSP 短信草稿和 WebView Browser Tester 的本地网页输入框测试，覆盖普通文本、密码、数字。未发送短信。最终包在独立 Notepad 3.0.6 中验证分段选字、中英文、连续输入、退格、数字、符号和换行。
- Android 15 模拟器（720 × 1440）验证系统搜索框拼音输入、横竖屏和底部三键及手势导航布局。测试用网页仅作为外部编辑器，输入法完全由原生 Android View 和 InputMethodService 实现。
- 尚无已授权的实体手机。微信、具体商用浏览器、厂商定制系统、实际音量和触感待真机验证。建议用非敏感样例在微信草稿、短信草稿、浏览器文本框和记事本中分别输入「你好，世界。」与「Ab123#」，切换密码框确认候选消失，再切回普通文本框检查状态。无需发送消息。

## 模拟器实测截图

[首页](docs/home.png) · [记事本与深色键盘](docs/notepad.png) · [横屏系统搜索](docs/landscape.png)
