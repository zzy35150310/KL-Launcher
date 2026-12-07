# 贡献指南

## 环境

- JDK **17**（JDK 25 会导致 Kotlin 编译器报 `IllegalArgumentException: 25.0.3`）
- Android SDK 34
- Gradle 用仓库自带 wrapper，不要另装

## 提交前

```bash
./gradlew :app:assembleDebug
```

至少保证编译通过；涉及界面改动的，附一张模拟器截图或说明所在页面。

## 代码约定

- 全部 Kotlin，包名 `com.kl.launcher`，UI 一律 Compose，不新增 XML 布局。
- 文案用中文，界面不做英文混排（品牌名、包名除外）。
- 新增网络请求必须走 `ForumClient` 的串行闸门（间隔 ≥ 3 秒），不要绕过。
- 新增数据表或字段要同步升级 `AppDatabase` 的 `version`；当前使用 `fallbackToDestructiveMigration`，说明清楚会被清库。

## 不接受的内容

- 绕过登录、积分、阅读权限、正版验证的功能
- 分发游戏本体、修改官方 APK
- 把抓取范围扩大到论坛 `robots.txt` 禁止的路径（`/search.php`、`/member.php`、`/api.php`）
- 内置任何非公开或需要授权才能获取的资源包

## 提交信息

用中文或英文都可以，建议一句话说清改了什么，例如：

```
修复首页卡片在横屏下的重叠
新增帖子正文下载入口识别
```
