# KL Launcher

面向 Android 的《Minecraft》基岩版第三方启动器：检测与启动游戏、抓取苦力怕论坛与 MCPEDL 国际资源、下载导入附加包、正版来源判定与服务器直连。

> 非官方项目，与 Mojang / Microsoft 无关联。不修改官方 APK、不绕过正版验证；应用本身不托管任何游戏安装包，下载入口指向 MCAPKS 收录的第三方网盘。

## 下载安装

**[最新版 KL-Launcher-v1.0.1.apk](https://github.com/zzy35150310/KL-Launcher/releases/latest)**（约 11.9 MB，debug 签名）

仓库里不放 APK（`.gitignore` 排除了构建产物），安装包都在 [Releases](https://github.com/zzy35150310/KL-Launcher/releases)。

装之前：Android 8.0 及以上；如果手机已有旧版，签名相同可直接覆盖。

![首页](docs/screenshots/01-home.png)

## 功能

| 模块 | 已实现 | 说明 |
| --- | --- | --- |
| 游戏检测 | 包名 `com.mojang.minecraftpe` 查询、版本号/版本代码、安装来源、最近更新时间 | 走 `PackageManager`，Android 11+ 已在 Manifest 声明 `<queries>` |
| 启动游戏 | `getLaunchIntentForPackage` 前台启动，失败回退应用信息页 / 商店页 | 无系统级「强制启动」接口，也不做 |
| 运行状态 | `UsageStatsManager` 判断最近 15 分钟是否到过前台 | 需用户手动授予「使用情况访问」权限，否则显示「状态未知」 |
| 论坛浏览 | 解析苦力怕论坛公开版块与帖子（列表、正文、公开回复、附件） | 只读公开页面，请求串行且间隔 ≥ 3 秒，本地缓存 30 分钟 |
| 资源获取 | 从帖子正文自动提取下载入口：直链文件 / 站内附件 / 网盘链接 | 直链与附件可进下载队列并一键导入；网盘链接提供复制与打开 |
| 国际资源 | 新增「国际资源」页：MCPEDL 镜像 mcpedl.org 的分类列表（模组 / 附加包 / 地图 / 材质 / 光影）、详情页按文件列出下载项，点下载时 POST `show_file.php` 换出 `file.mcpedl.org` 真实直链（`.mcpack` / `.mcaddon` / `.mcworld`） | 原站 mcpedl.com 有 Cloudflare 挑战，只能走公开镜像；换链失败时可「复制直链」自己去浏览器下 |
| 模组管理 | 导入 `.mcpack` / `.mcaddon` / `.mcworld`，分类、搜索、收藏、安装、分享、导出 | 文件存放于应用私有目录，不上传服务器 |
| 下载 | OkHttp + HTTP Range 断点续传，前台服务 `dataSync` 通知进度 | 支持暂停 / 继续 / 重试 / 取消，进程被杀后重开会自动接回未完成任务，完成后一键导入 |
| 正版中心 | 识别国际版 / 网易中国版与实际安装渠道；一键在本机应用商店搜索、打开网易与国际官网；8 个正版服务器（Hypixel / The Hive / CubeCraft / Galaxite / NetherGames / Mineville / Lifeboat / Zeqa）支持「连接」直连与复制；可粘贴 `play.xxx.net:19132` 或 `minecraft://connect?serverUrl=…` 让游戏直接连 | 直连走 `minecraft://` 深链，游戏不支持时自动复制地址兜底；国内用不了 Google Play，所以不跳 Play |
| 我的服务器 | 自己填地址和端口（默认 19132）存本地，点「连接」直接交给游戏；支持从剪贴板识别 `host:port` 或 `minecraft://` 链接 | 存在 SharedPreferences，不上传；同名同地址去重 |
| 安装本地包 | 选自己手上的 `.apk`，读取包名/版本并判定「基岩版国际安装包 / 网易中国版 / 其他应用」，确认后交给系统安装器 | 启动器不提供任何游戏下载源、不改包、不代签名；装完回正版中心点「重新检测」即可启动 |
| 版本下载 | 读 MCAPKS 开放接口（`get-vslist.php` / `get-download.php`），按本机 ABI 自动匹配 `v8a` / `v7a`，列出该版本对应架构的网盘地址，123 云盘排首位并标注「免登录可下」 | 站点只提供网盘分享页、没有 APK 直链；实测夸克要扫码、UC 要客户端、迅雷与百度要登录 |
| 界面 | 横屏优先、跟随传感器（`sensor`）：横屏走左侧 `NavigationRail`，竖屏自动切成底部 `NavigationBar` | Jetpack Compose + Material 3，苦力怕配色 |

## 截图

| 国际资源（MCPEDL 镜像） | 资源详情：逐个文件取真实直链 | 下载完成 1.72 MB · 一键导入 |
| --- | --- | --- |
| ![国际资源](docs/screenshots/05-intl-sources.png) | ![详情](docs/screenshots/06-intl-detail.png) | ![完成](docs/screenshots/07-download-done.png) |

| 导入后在模组中心 | 苦力怕论坛公开数据 | 正版中心：服务器直连 |
| --- | --- | --- |
| ![模组](docs/screenshots/08-library.png) | ![论坛](docs/screenshots/02-forum.png) | ![正版](docs/screenshots/04-official-center.png) |

安装本地安装包：只做包名与版本校验，再交给系统安装器

![安装本地包](docs/screenshots/10-install-apk.png)

## 技术栈

- Kotlin 2.0.21 + Jetpack Compose（Compose BOM 2024.09.03）+ Material 3
- Navigation Compose、Room 2.6.1（KSP）、DataStore Preferences
- OkHttp 4.12、Jsoup 1.17
- AGP 8.7.3 / Gradle 8.11.1 / compileSdk 34 / minSdk 26

## 目录结构

```
app/src/main/java/com/kl/launcher/
├── MainActivity.kt          入口，处理分享导入
├── data/
│   ├── AppContainer.kt      简易依赖容器
│   ├── minecraft/           包查询、启动、运行状态
│   ├── forum/               论坛公开页抓取与解析（含下载入口识别）
│   ├── intl/                MCPEDL 镜像抓取、show_file 换直链
│   ├── library/             资源导入、校验、安装 Intent
│   ├── db/                  Room 实体、DAO、数据库
│   └── prefs/               DataStore 设置
├── download/                前台服务 + 断点续传
└── ui/
    ├── AppRoot.kt           导航与横屏侧边栏
    ├── components/          卡片、状态标签、苦力怕像素图形
    ├── screens/             首页 / 论坛 / 国际资源 / 模组 / 下载 / 我的 / 设置 / 正版中心
    └── theme/               配色与排版
docs/
├── 01-技术可行性分析.md      能力边界与系统限制的完整说明
└── screenshots/             界面截图
```

## 构建

需要 JDK 17 与 Android SDK 34：

```bash
# macOS 示例
export JAVA_HOME=$(/usr/libexec/java_home -v 17)   # 或 Homebrew 的 openjdk@17
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties
./gradlew :app:assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

注意事项：

- **不要用 JDK 25 构建**。Kotlin 2.0.21 的编译器无法解析 `25.0.3` 这类版本号，会直接抛 `java.lang.IllegalArgumentException: 25.0.3`。
- 仓库里不含签名文件。需要发布版时在根目录创建 `keystore.properties`（已在 `.gitignore` 中）：

  ```properties
  storeFile=app/kll-release.jks
  storePassword=***
  keyAlias=kll
  keyPassword=***
  ```

  没有该文件时 `release` 会自动回退 debug 签名，方便他人 clone 后直接打包试装。
- `settings.gradle.kts` 配了阿里云 Maven 镜像，海外网络可自行删掉这几行。

## 已知限制

- Android 10+ 分区存储：无法直接写入 `com.mojang.minecraftpe` 的私有目录，附加包只能通过系统 Intent 交给 Minecraft 导入。
- 苦力怕论坛的资源帖大多使用百度网盘 / 夸克网盘，需要登录或在客户端操作，启动器只能提供复制与打开，无法代为下载文件。
- 论坛 `robots.txt` 禁止抓取 `/search.php`、`/member.php`、`/api.php`，所以搜索与登录一律走内置 WebView，由用户自己操作。
- mcpedl.com 原站有 Cloudflare 挑战，程序化抓取不可用；国际资源页走的是公开镜像 mcpedl.org，它的文件走 `file.mcpedl.org` 的 CDN，国内速度不稳定（实测同一个 1.7 MB 的包有时几秒下完，有时卡到超时），所以详情页同时提供「下载」和「复制直链」两条路。
- `minecraft://` 服务器深链的支持因版本、渠道而异，打不开时启动器会复制地址，需要进游戏「服务器」里手动添加。
- 国际版基岩版在安卓上只由 Google Play 分发，国内无法直接下载或更新；国内可正常获取的是网易代理的中国版（`com.netease.mc.*`，含各渠道包）。启动器只做识别与引导，不提供任何绕过方式。
- 项目只读公开页面，不实现任何绕过登录、积分、权限或正版验证的能力。
- 不内置第三方游戏安装包下载源。要装国际版请自行购买后通过 Google Play 安装，或用「安装本地安装包」装你自己准备好的官方包；本仓库不分发游戏本体。

## 参与贡献

见 [CONTRIBUTING.md](CONTRIBUTING.md)。提交前请确认改动不涉及绕过第三方平台限制或分发有版权的游戏资源。

## 许可证

代码以 [MIT License](LICENSE) 开源。论坛帖子、模组、截图中的第三方内容版权归原作者与苦力怕论坛所有，不在本项目授权范围内。
