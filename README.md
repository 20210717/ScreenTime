# 屏幕记录（ScreenTime）

只读 Android 系统使用记录的 App：按天查看亮屏期间用了哪些应用，以及每次锁屏持续多久。不需要 root，不常驻、不联网、不写本地数据库。

![界面示意](docs/preview.png)

## 功能

- **亮屏时间**：最近 7 天汇总、最常用应用排行、每次亮屏的彩色时间线
- **锁屏时间**：最近 7 天汇总、作息带（可按住或横向滑动查看时刻与状态）、按天锁屏列表
- **多语言**：跟随系统首选语言，中文系统显示中文，其他语言统一显示英文；界面文案、日期、时长和弹窗同步切换
- **明暗模式**：跟随系统浅色/深色外观自动切换，不提供应用内开关

## 权限

| 权限 | 用途 |
|---|---|
| `PACKAGE_USAGE_STATS` | 读取系统使用记录，需要在「设置 → 应用 → 特殊权限 → 使用情况访问」手动授予 |
| `QUERY_ALL_PACKAGES` | 将包名转换为应用名称（Android 11+） |

App 没有网络、存储、位置权限，也没有后台服务。

## 安装

从 [Releases](../../releases) 下载 APK：

```bash
adb install -r ScreenTime-v3.5.apk
```

包名固定为 `com.yg.screentime`。覆盖安装会保留数据和已授予的权限；卸载重装后需要重新授予使用情况访问权限。

## 构建

需要 JDK 17、Android SDK 34。

```bash
cp local.properties.example local.properties   # 填写 sdk.dir
./gradlew assembleRelease
```

不配置签名会生成 unsigned APK。需要签名的 release 时，在 `local.properties` 填写 `RELEASE_STORE_FILE`、`RELEASE_STORE_PASSWORD`、`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`；签名材料和 `local.properties` 都不入库。

零第三方依赖，只使用 Android framework。

## 数据口径

- 数据来自系统 `UsageStats` 最近 7 天的事件，App 不自行记录
- 锁屏 = 熄屏到下一次亮屏
- 跨 0 点的会话按天切分，各日只统计本日部分
- 只计焦点应用，过滤 `com.android.systemui` 和 `android`
- 窗口起点之前已经开始的状态没有开关事件，不纳入统计

## 更新记录

见 [CHANGELOG.md](CHANGELOG.md)。

## 致谢

感谢 DeepSeek Harness 与 workbuddy 的支持与帮助。

## License

[MIT](LICENSE)
