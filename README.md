# 屏幕记录（ScreenTime）

一个只读 Android 系统账本的屏幕使用记录 App：把**每一次亮屏里用了哪些应用**、**每一次锁屏多久**，按天摊开看。

不需要 root，不常驻，不开前台服务，不落盘，不联网。打开 App 现读，关掉什么都不留。

![界面示意](docs/preview.png)

> 上图是界面示意图，真机截图见 `docs/`。

## 两个页面

顶部切换「亮屏时间 / 锁屏时间」。

**亮屏时间**

- 汇总：最近 7 天总亮屏时长、次数、日均、应用内占比、最长一次
- 最常用：按总时长排名的应用，默认 10 个，可展开到 30 个
- 时间线：每次亮屏一张卡，**横向彩色时间条**按顺序显示这次用了哪些应用、各占多久。同一个应用在任何地方都是同一个颜色（包名 hash 取色相）

**锁屏时间**

- 汇总：总锁屏时长、次数、日均、平均每次、最长一次、最短一次
- **作息带**：最近 7 天，每天一条横向 24 小时，绿 = 亮屏，空白 = 锁屏。一眼看出几点起、几点睡、白天碎不碎
- 作息带支持**探针**：按住或横向滑动，出现游标线，顶部实时显示那一刻的时刻、是亮屏还是锁屏、这一段持续多久
- 按天列表：每次锁屏一张卡，下面一条比例条表示相对当天最长锁屏的长度

## 数据从哪来

Android 从 5.0 起就有 `UsageStatsService`，它在后台无条件地把每一条 `ACTIVITY_RESUMED / PAUSED`、`SCREEN_INTERACTIVE / NON_INTERACTIVE` 写进系统账本。这不是给第三方用的功能，是系统基础设施——数字健康、电池管理、通知排序、Doze 判定都吃这份数据。

所以这个 App **不记录任何东西**，它只是：

```
queryEvents(now - 7d, now)
        │
        ├─ 亮屏状态机  → 每次亮屏 + 这次亮屏里的前台应用段
        └─ 熄屏状态机  → 每次锁屏（熄屏到下次亮屏）
                │
                ▼
        内存里算好，直接渲染
```

一次 `queryEvents` 同时喂两个状态机，两个页面共用同一份结果，切 Tab 不重新读盘。

## 权限

只有两个：

| 权限 | 用途 |
|---|---|
| `PACKAGE_USAGE_STATS` | 读系统账本。需要在「设置 → 应用 → 特殊权限 → 使用情况访问」里**手动授予**，App 只能跳转过去，不能自己申请 |
| `QUERY_ALL_PACKAGES` | 把包名换成应用名。Android 11+ 的包可见性限制 |

**没有**网络权限、没有存储权限、没有位置、没有后台服务。

## 安装

从 [Releases](../../releases) 下载 APK：

```bash
adb install -r ScreenTime-v3.3.apk
```

装好后打开 App，点顶部黄色条去授予「使用情况访问权限」，回来自动出最近 7 天数据。

包名固定为 `com.yg.screentime`，后续版本可以覆盖升级；卸载重装会清掉这个权限，需要重新授予。

## 构建

需要 JDK 17 + Android SDK（compileSdk 34）。

```bash
git clone <repo>
cd ScreenTime
cp local.properties.example local.properties   # 填自己的 sdk.dir
./gradlew assembleRelease
```

不填签名信息也能构建，只是产出 unsigned APK。想构建已签名的 release，在 `local.properties` 里补上：

```properties
RELEASE_STORE_FILE=/path/to/your.jks
RELEASE_STORE_PASSWORD=******
RELEASE_KEY_ALIAS=******
RELEASE_KEY_PASSWORD=******
```

> 签名材料**不进仓库**，`.gitignore` 已排除 `*.jks` / `*.keystore` / `local.properties`。
> 国内网络下 Gradle 下载慢，可以把 `gradle/wrapper/gradle-wrapper.properties` 里的 `distributionUrl` 换成腾讯或阿里镜像。

零第三方依赖，只用 Android framework，没有 AndroidX、没有 Kotlin 运行时。

## 数据口径

- **锁屏 = 熄屏**：`SCREEN_NON_INTERACTIVE` → 下一次 `SCREEN_INTERACTIVE`。不等于锁屏界面（keyguard）。
- **按 0 点切开**：跨 0 点的会话在两天各算本日部分，所以每天的合计不会超过 24 小时。列表里两天的卡片各出现一段，标注「跨天 · 本日部分 · 整段 X」。
- **只记焦点应用**：分屏/画中画时只认最新切上来的那个，所以「应用内合计」不会超过亮屏总时长。
- **`com.android.systemui` 和 `android` 被过滤**，桌面（launcher）照常显示。
- **7 天是硬上限**：`UsageStatsService` 的保留策略，root 也读不到更早的事件。
- **窗口起点被截断的那一段会丢**：起点之前就已经亮着/熄着的状态没有开关事件。

## 已知限制

- 系统账本的时间戳比实时广播早 1–3 秒，所以回填出的时刻会略早。
- 分屏、画中画的副窗口时长不计入。
- 部分 ROM 的省电策略可能影响 `UsageStats` 写入完整性。

## 液态玻璃是怎么画的

没有图片资源，也没有用 `RenderEffect`（要 API 31+，而且做不了「模糊背后内容」）：

```
LiquidBackground    浅蓝→浅紫→浅青 LinearGradient
                  + 4 个 RadialGradient 光斑（中心 24% 透明，边缘渐隐）
        ↓
glassCard         70% 半透明白 + 1dp 高光描边 + 20dp 圆角 + 阴影
```

光斑用 `RadialGradient` 画，边缘自带柔化，不需要额外模糊，滚动不掉帧。

## 更新记录

见 [CHANGELOG.md](CHANGELOG.md)。

## License

[MIT](LICENSE)
