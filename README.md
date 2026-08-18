# DeepSeek Harness Panel(Android Studio 插件)

把 [DeepSeek Harness](https://github.com/deepseek-ai/deepseek-harness) **网页版本体**嵌入
Android Studio 工具窗口(JCEF / Chromium 内核),并自动管理后端 `dsh web` 进程。
面板里运行的就是真正的网页应用——会话、预设、动态插件、审批、模型设置、提供方管理等
所有功能与浏览器端 100% 一致,不是简化复刻。

## 功能

- **工具窗口内嵌网页版**:View → Tool Windows → DeepSeek Harness
- **后端自动管理**:打开面板时探测 `127.0.0.1:3080`
  - 已在运行(比如终端里开着 `dsh web`)→ 直接嵌入,状态栏显示"外部启动",不会误动你的进程
  - 未运行 → 自动拉起后端(自动发现 node:设置里的 nodePath → PATH → `~/.nvm` 最新版),日志在 `~/.dsh/studio-web.log`
- **工具栏**:刷新 / 启动·停止服务 / 在系统浏览器打开
- **设置页**(Settings → Tools → DeepSeek Harness):网页地址、自动启动开关、node 路径、dsh 启动脚本路径
- **数据互通**:会话与设置和网页版共用(`~/.dsh`),无需迁移

## 安装(直接使用预构建包)

1. 下载 `dist/deepseek-harness-studio-1.0.0.zip`(本仓库自带)或自行构建(见下)
2. Android Studio → **Settings → Plugins → ⚙ → Install Plugin from Disk…** → 选择该 zip → **重启 IDE**
3. 打开面板:**View → Tool Windows → DeepSeek Harness**

> **关于 JCEF(嵌入式浏览器运行时)**:Android Studio 的发行版不打包 JCEF。
> 实测 AS 在检测到需要时会**自动从 JetBrains 官方市场下载并安装
> "Web Browser (JCEF)" 插件**(与你的 AS 版本精确匹配),无需手动处理;
> 若你的环境没有自动下载,可在 Plugins → Marketplace 搜索 **"Web Browser (JCEF)"**
> (发布者 JetBrains)手动安装。装好后重启 AS 再打开面板即可。
> 若仍报 "JCEF is not supported in this env",先确认该插件出现在
> Settings → Plugins → Installed 列表中。

## 前置依赖(运行期)

- Android Studio 2026.1 系列(平台 build **261.x**;其他大版本需按下方"构建"一节调整 `since-build`/`until-build` 后重新构建)
- Node.js(后端 `dsh web` 需要;若 AS 的 PATH 里没有 node,可在插件设置里填绝对路径)
- DeepSeek Harness 的凭证:API key 写入 `~/.dsh/.credentials.yaml`(与 CLI/网页版共用),后端才能调用模型

## 使用

| 操作 | 说明 |
|---|---|
| 打开面板 | View → Tool Windows → DeepSeek Harness;首次打开会自动探测/启动后端 |
| 停止服务 | 工具栏"停止服务"(仅对插件自己启动的后端有效;外部启动的不会被动) |
| 刷新页面 | 工具栏"刷新" |
| 外部浏览器 | 工具栏"浏览器打开" |
| 改地址/路径 | Settings → Tools → DeepSeek Harness |

## 从源码构建

要求:JDK 21、可写的 Android Studio 安装目录(插件 SDK;snap 挂载只读,需复制一份)。

```bash
# 1) 准备 SDK(以 snap 安装为例,复制成可写目录)
cp -a /snap/android-studio/current /home/you/android-studio-local

# 2) 构建
./gradlew buildPlugin -Pdsh.idePath=/home/you/android-studio-local

# 产物: build/distributions/deepseek-harness-studio-1.0.0.zip
```

说明:
- 未传 `-Pdsh.idePath` 时使用 `build.gradle.kts` 里的默认路径(可自行修改)
- 目标平台版本在 `build.gradle.kts` 的 `patchPluginXml`(`sinceBuild`/`untilBuild`)与
  `src/main/resources/META-INF/plugin.xml` 的 `<idea-version>` 中声明;换 Android Studio
  大版本后改这两处并重新构建
- `buildSearchableOptions` 已禁用(需可运行的无头 IDE,对本插件无实质影响)
- 验证/发布到市场的 `verifyPlugin` 任务会下载整套 IDE 发行版,本地迭代可用
  `-x runPluginVerifier -x verifyPlugin` 跳过

## 源码结构

```
src/main/java/com/dsh/studio/
  DshToolWindowFactory.java   # 工具窗口:JCEF 浏览器 + 工具栏 + 状态
  DshServerManager.java       # 后端生命周期:探测/启动/就绪轮询/停止、node 自动发现
  DshSettings.java            # 持久化配置(网页地址/自动启动/路径)
  DshSettingsConfigurable.java# 设置页
src/main/resources/META-INF/plugin.xml
```

## 已知限制

- `until-build` 为 `261.*`:Android Studio 升级到大版本(262+)后插件会被自动禁用,按"从源码构建"一节调整版本并重建
- 内嵌面板依赖本机后端服务(默认 127.0.0.1:3080);插件只负责拉起/停止它自己启动的进程

本插件与 [deepseek-harness](https://github.com/deepseek-ai/deepseek-harness) 后端配套使用。
