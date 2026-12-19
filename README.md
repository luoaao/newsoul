# New Soul (Fork)

> 本项目基于 [JuanZoran/NewSoul-Releases](https://github.com/JuanZoran/NewSoul-Releases) 修改而来。
> 原作者为 **JuanZoran**，原项目采用 **GPL-3.0-only**。
> 因原项目已停止更新，此分支自行维护并修复问题。
> **本分支与原项目作者无关**，问题请提交至本仓库 [Issues](https://github.com/luoaao/newsoul/issues)。

Soul 的 LSPosed API 102 插件，包含聊天工具、隐私控制、广场筛选、无水印下载、主页插眼和 AI 回复。
包名为 `io.github.luoaao.newsoul`，与原版 `io.github.juanzoran.newsoul` 不同，两者可共存但配置不共享。

## 下载

在 [Releases](https://github.com/luoaao/newsoul/releases/latest) 下载 APK。

> ⚠️ **签名与原版不同。** 不要试图覆盖安装原版，也不要用本版本覆盖原版。
> 原版的插件配置和 AI 密钥存放在 Soul 的数据目录中，两个版本共用同一份配置文件名，切换时请先备份。

## 安装

1. 安装 APK
2. 在 LSPosed 中启用 **New Soul (Fork)**，并勾选作用域 `Soul`
3. **重启 Soul**（hook 只在进程启动时注入，不重启不生效）
4. 长按 Soul 底部导航图标打开插件设置

AI 回复支持 DeepSeek、小米 MiMo 和自定义 OpenAI 兼容接口，密钥在插件内自行配置。

## 与原版的差异

### 修复

- **AI 把对方昵称当作签名**：宿主 `signature` 字段存的其实是昵称，原版标注错误，导致模型说“你的签名是 XXX”
- **AI 用用户自己的名字称呼对方**：`targetToMeAlias` 存的是用户自己的名字（target to me = 我），原版当成“给对方的备注”传给模型。现已不传该字段
- **图片/表情包内容无法作为回复依据**：模型从图片画面里读到的文字在上下文中没有文本副本，原版逐字校验必然失败，导致正确输出被判成“事实引用与本轮资料不符，请重新生成”
- **系统引导卡片被误判**：`type=35 / JsonMsg / messageType=common_rich_tip` 是宿主引导横幅，原版计入“对方发来未解析消息”，会干扰对话状态判断
- 清理日志双写（同一句话在 logcat 打印两次）

### 新增 / 改进

- **回复风格与表达方式解耦**：两者可独立选择
- **自定义风格库**：最多 12 个，可在设置后台增删改，加入风格网格供选择
- **设置与对话获取解耦**：长按 AI 入口可进入“不读取对话”模式，直接进设置而不必先刷一遍聊天
- 修复表达方式选择区 UI 溢出

### 移除（本 fork 相对原版）

- 原作者收款码与捐赠入口
- 蓝奏云网盘更新检查（改为读取 GitHub Releases）
- 原作者 Telegram 群组与发布机器人入口（改为 GitHub Issues）
- 内部版发版脚本

## 构建与验证

依赖 JDK 17、Python 3、curl、unzip、Android SDK platform 35 / build-tools 35.0.0。
SDK 脚本的 `ANDROID_HOME` 默认 `/opt/android-sdk`；Gradle 需设置该环境变量或本机 `local.properties`。
源码和资源统一位于 `app/src/main/`。

```sh
bash tests/run-regression-tests.sh
# 自备 PKCS12 签名文件与密码文件
export NEWSOUL_SIGNING_KEYSTORE=/path/to/release.p12
export NEWSOUL_SIGNING_PASSWORD_FILE=/path/to/password
export NEWSOUL_SIGNING_ALIAS=newsoul-release
bash build-sdk.sh
```

产物：`build/sdk/public/new-soul-<versionName>.apk` 及同名 ZIP。
Gradle 使用 `:app:assembleRelease`；调试构建使用本机标准 Android debug 签名。
正式包的映射按 APK 哈希保存在 `build/protection-evidence/`，由构建者私下保存。
自行签名的 APK 需与手机上已有 APK 的签名一致才能覆盖安装。

## 适配的 Soul 版本

4.88.0、6.37.0、6.38.0、6.39.0、6.43.0。其他版本未适配。

## 许可证

本项目采用 GPL-3.0-only，全文见 [LICENSE](LICENSE)。本 fork 的修改部分同样以 GPL-3.0-only 发布。
第三方组件的许可证和来源见 [NOTICE](app/src/main/resources/newsoul/third-party/NOTICE.txt)。
