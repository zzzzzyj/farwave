# 远波 · FARWAVE

远波是一款为 Android 8.0 及以上设备设计的拟物风格网络收音机。支持横竖屏，拨动金属滚轮就能切台，玻璃面板显示台名和电台所在地的时间。内置 14 个电台，也可以导入自己的直播源。电台库保存在本机，无需注册。

<p>
  <img src="design/farwave/v9/landscape-ivory.png" width="600" alt="远波横屏，象牙白">
</p>

[炭黑横屏](design/farwave/v9/landscape.png) · [关机状态](design/farwave/v9/off.png) · [炭黑竖屏](design/farwave/v9/portrait.png) · [象牙白竖屏](design/farwave/v9/portrait-ivory.png) · [收音机设置](design/farwave/v9/settings.png) · [构建与安装](#构建与安装)

## 开始收听

初次打开时显示屏熄灭，右上角的哑光方键略微凸起。按一下，键帽微微下沉，电源符号亮起淡淡的琥珀色，收音机开始播放「中国之声」。转动滚轮，刻度会从短指针下滑过。再按一次电源键，按键弹起，电源图标和显示屏熄灭。关机后滚轮依然能转动，但不会换台。再次开机时继续收听上次选中的电台。

默认横屏，转动手机不会切换布局。轻点右上角的齿轮进入「收音机设置」，在「屏幕方向」中选择横屏或竖屏。选择后立即生效，下次打开沿用上次的选择。

| 操作 | 用法 |
| --- | --- |
| 定时关闭 | 开机后长按电源开关，可设置 5–90 分钟后关闭，每次调节 5 分钟。 |
| 调台 | 竖屏向左、横屏向上拨到下一台，反向拨回上一台。短拨逐台切换，长拨连续预览，停稳后切台。惯性滚动时再次按住可刹停。 |
| 管理电台 | 点齿轮，在设置顶部进入「电台列表」。关机时可以管理电台，开机后可以选台。玻璃面板仅显示信息。 |
| 屏幕常亮 | 在齿轮设置中打开「屏幕常亮」，远波留在前台时手机不会自动熄屏，收音机关机或暂停时也生效。切到后台后恢复系统休眠策略。默认关闭，升级会沿用原来的常亮偏好。 |
| 切换皮肤 | 点齿轮，在「外观」中选择炭黑或象牙白。 |
| 后台播放 | 返回桌面后可通过系统媒体控件暂停或恢复，音量由手机音量键控制。 |

默认开启沉浸式全屏，从屏幕边缘向内滑动可临时唤出系统栏。设置中还可以切换屏幕方向、外观或关闭全屏。

## 内置电台

滚轮按完整电台库的顺序调台，「中国」分组排在最前面，其余电台保持原有顺序。分组用于排序和搜索。

| 分组 | 电台 |
| --- | --- |
| 中国 | 中国之声、经济之声、北京新闻广播、长三角之声、江苏故事广播、浙江之声、浙江交通之声、湖南交通广播、广东新闻广播 |
| 澳大利亚 | ABC MULTI、ABC RADIO |
| 德国 | DLF、DLF KULTUR |
| 美国 | WNYC 93.9 |

删除内置电台后，重启应用不会自动恢复。需要找回时，进入「设置」点「补回内置电台」。

国内预设使用 `cnr.cn` 的 HTTPS HLS 直播地址。海外预设参考 [ABC Pacific](https://www.abc.net.au/pacific/ways-to-listen)、[Deutschlandradio](https://www.deutschlandradio.de/streamingdienste-100.html) 和 [WNYC](https://prod.wnyc.org/audio-other-formats/) 的公开收听说明。节目由各电台直接提供，实际可用性受网络、地区和直播地址变更影响。

## 导入与备份

打开「电台列表」，按需要选择操作。

- **添加** — 填写台名和 HTTP 或 HTTPS 直播地址，优先使用 HTTPS。HLS 直播请直接粘贴在线 `.m3u8` 地址。普通网页地址和下载到本地的 HLS 分片清单无法直接导入。
- **导入** — 选择 UTF-8 编码的 M3U、PLS、TXT 或 JSON 文件。TXT 每行写一个直播地址。单个导入文件和保存后的电台库各限 2 MiB。
- **备份** — 将电台库导出为 `Farwave.json`，换机时用「导入」恢复。相同地址保留本机的名称、城市、时区和分组。旧版备份中的收藏标记会被忽略。

### JSON 示例

```json
{
  "stations": [
    {
      "name": "示例台",
      "url": "https://example.org/live.m3u8",
      "city": "上海",
      "zone": "Asia/Shanghai",
      "group": "中国"
    }
  ]
}
```

导入 JSON 时只有 `url` 必填。示例地址仅用于展示格式，请替换为自己有权访问的直播地址。省略 `zone` 时使用手机时区。

**备份可能包含访问令牌。** 导出的文件保留完整直播地址，请妥善保管，分享前先检查网址参数。

## 构建与安装

当前版本为 **0.9.7 调试版**。仓库保留 Gradle Wrapper，APK 在本地生成。可用 Android Studio 打开项目根目录，也可以在命令行构建。

1. 准备 JDK 17 或 21、Android SDK Platform 35 和 Build Tools 35.0.0。
2. 设置环境变量 `ANDROID_HOME`，或在项目根目录的 `local.properties` 中填写 `sdk.dir`。
3. 在项目根目录运行对应平台的命令。

**Windows PowerShell**

```powershell
.\gradlew.bat :app:assembleDebug
```

**macOS / Linux**

```sh
sh ./gradlew :app:assembleDebug
```

生成的安装包位于 `app/build/outputs/apk/debug/远波 Radio.apk`。可以复制到手机安装，也可以在设备已开启 USB 调试并授权后运行以下命令。

```sh
adb install -r "app/build/outputs/apk/debug/远波 Radio.apk"
```

覆盖安装需要新旧安装包签名一致。换电脑构建时，调试签名可能不同，建议先备份电台库。

## 开发与验证

项目使用 Kotlin、Jetpack Compose 和 Media3。[应用源码](app/src/main/java/dev/farwave/radio/)与[单元测试](app/src/test/java/dev/farwave/radio/)按功能组织。

| 文件 | 职责 |
| --- | --- |
| `MainActivity.kt`、`Panels.kt`、`Settings.kt` | 窗口、手势、设置与电台管理 |
| `Deck.kt`、`ReceiverSkin.kt` | 计算横竖屏布局与触控范围，用 Canvas 绘制机身、调谐指针和自锁式电源键 |
| `Thumbwheel.kt`、`Tuning.kt` | 绘制滚轮齿纹，计算滚动惯性和刻度吸附 |
| `RadioState.kt`、`RadioService.kt` | 选台、播放状态、后台媒体会话和定时关闭 |
| `Station.kt` | 内置电台、分组排序、导入导出与数据迁移 |

运行单元测试和 Android Lint 检查。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

0.9.7 已在 Android 16 模拟器上检查两款皮肤的横竖屏布局、滚轮换台、电源键开关与长按定时、长台名显示，并用本地静音流测试播放。截图中的电台名称和数量用于演示。各直播源的实际播放和长时间锁屏收听仍需实测。
