# 禁享输入法更新日志

[最新版本](https://github.com/UuUnuN/NoShareKeyboard/releases/latest) · [所有版本](https://github.com/UuUnuN/NoShareKeyboard/releases)

v0.1.0 至 v0.4.0 的提交由本地留存的发布源码快照恢复。Git 提交日期记录的是导入时间。每个版本都有单独的 Git 标签，下载附件时请核对对应版本的 SHA-256。

## [v0.5.0](https://github.com/UuUnuN/NoShareKeyboard/releases/tag/v0.5.0)

### 输入引擎

- 接入 librime 1.16.1、万象 Pure 18.4.0 和 Octagram 简体语法模型。首次加载时校验本地文件，损坏时尝试从内置资源恢复。初始化失败可继续使用基础拼音。
- 新增小鹤双拼、九宫格、五笔 86、五笔画及部首查字。额外布局使用独立索引。
- 支持可选模糊音、拼音栏英文推荐、关键词 Emoji 和基于刚刚选中词语的下一词建议。
- 英文拼写辅助可选开启，支持常用缩写、短语及拼写建议。保留原先的英文直接输入模式。

### 键盘与编辑

- 将编码和候选放进固定高度的工具栏，避免按下首个字母、选词和退格时键盘跳动。支持一键清空预编辑、长按查读音。
- 新增左右单手布局、竖屏数字行、宽屏右侧数字区、跟随系统主题、配色和键帽调整。
- 支持空格滑动控制光标、长按数字与符号、单次大写、成对符号、大号数字键盘和可选手势。
- 新增编辑工具、Emoji 收藏、分类符号、快捷短语、日期时间、金额转换和 Unicode 查询。
- 增加用户主动导出或恢复设置及合并自定义词库的入口。

### 升级前需知

APK 约 393 MB，首次加载万象需要额外约 456 MB 私有存储。模型不会在使用时联网下载。本版与 v0.4.0 的测试签名一致。已验证 Android 10 x86_64 模拟器、66 项 JVM 测试和 Android Lint。详情见[验收与限制](docs/FEATURES.md)。

[比较 v0.4.0 与 v0.5.0](https://github.com/UuUnuN/NoShareKeyboard/compare/v0.4.0...v0.5.0)

## [v0.4.0](https://github.com/UuUnuN/NoShareKeyboard/releases/tag/v0.4.0)

- 内置 82,853 条英文词汇。首字母输入即可查询本地候选，支持横向滚动和展开。
- 保留用户已输入的大小写，点词补齐剩余字母。删除后重新匹配，换语言和结束输入时清空当前前缀。
- 支持管理自定义英文词，密码框禁用英文建议。

[比较 v0.3.0 与 v0.4.0](https://github.com/UuUnuN/NoShareKeyboard/compare/v0.3.0...v0.4.0)

## [v0.3.0](https://github.com/UuUnuN/NoShareKeyboard/releases/tag/v0.3.0)

- 将拼音原文和中文候选分开显示，单个字母也可见。点原文或按回车提交字母。
- 调整全拼、前缀、简拼和整句排序。支持展开更多候选，退格同步刷新。
- 增加[逐项输入验收记录](docs/验收记录.md)。

[比较 v0.2.0 与 v0.3.0](https://github.com/UuUnuN/NoShareKeyboard/compare/v0.2.0...v0.3.0)

## [v0.2.0](https://github.com/UuUnuN/NoShareKeyboard/releases/tag/v0.2.0)

- 加入中文本地词库、拼音索引、简拼匹配、基础组句和按频率排序。
- 支持添加、删除自定义词语，按需开启本地学习，分别清空词频与自定义词库。

[比较 v0.1.0 与 v0.2.0](https://github.com/UuUnuN/NoShareKeyboard/compare/v0.1.0...v0.2.0)

## [v0.1.0](https://github.com/UuUnuN/NoShareKeyboard/releases/tag/v0.1.0)

- 首个可在 Android 系统中启用的原生输入法。提供启用引导、状态页和试打区。
- 提供 QWERTY 字母、基础拼音候选、中英文切换、数字和符号键盘。
- 可设置浅色和深色主题、键盘高度、音效与振动。
