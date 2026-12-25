# 远波 · FARWAVE

远波是一款为 Android 8.0 及以上设备设计的拟物风格网络收音机。横拨金属滚轮就能切台，玻璃面板显示台名和电台所在地的时间。内置 14 个电台，也可以导入自己的直播源。电台库和收藏保存在本机，无需注册。

<p>
  <img src="design/farwave/v2/carbon.png" width="240" alt="远波 R-03 炭黑皮肤">
  <img src="design/farwave/v2/ivory.png" width="240" alt="远波 R-03 象牙白皮肤">
</p>

[查看调台演示](design/farwave/v2/preview.mp4) · [查看中国波段](design/farwave/china-band.png) · [构建与安装](#构建与安装)

## 开始收听

首次打开时默认选中「中国之声」，按左下角的橙色电源键开始收听。下次打开会记住上次选台，播放需要手动开启。

| 操作 | 用法 |
| --- | --- |
| 播放与定时 | 短按电源键播放或停止，长按可设置 5–90 分钟后关闭，每次调节 5 分钟。 |
| 调台 | 横滑滚轮预览，松手停稳后切台。惯性滚动时再次按住可刹停，点两侧箭头可逐台切换。刻度数字表示当前波段内的序号。 |
| 波段与收藏 | 点底部第二个键选择全部、收藏或某个分组。点星标键收藏或取消收藏当前台。 |
| 管理电台 | 点玻璃面板或最右侧的列表键，按名称、城市或分组搜索，也可添加、编辑和删除电台。 |
| 切换皮肤 | **长按最右侧的列表键**，在「收音机设置」的「外观」中选择炭黑或象牙白。也可以从电台列表进入「设置」。 |
| 后台播放 | 返回桌面后可通过系统媒体控件暂停或恢复，音量由手机音量键控制。 |

默认开启沉浸式全屏，从屏幕边缘向内滑动可临时唤出系统栏。设置中还可以调整触觉反馈、关闭全屏或开启播放时屏幕常亮。

## 内置电台

「全部」波段优先显示分组名为「中国」的电台，其余电台保持原有顺序。只想听国内电台时，点波段键选择「中国」即可。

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
- **备份** — 将电台库和收藏导出为 `Farwave.json`，换机时用「导入」恢复。相同地址保留本机的名称、城市、时区和分组，任一侧已收藏就保留收藏。

### JSON 示例

```json
{
  "stations": [
    {
      "name": "示例台",
      "url": "https://example.org/live.m3u8",
      "city": "上海",
      "zone": "Asia/Shanghai",
      "group": "中国",
      "favorite": true
    }
  ]
}
```

导入 JSON 时只有 `url` 必填。示例地址仅用于展示格式，请替换为自己有权访问的直播地址。省略 `zone` 时使用手机时区。

**备份可能包含访问令牌。** 导出的文件保留完整直播地址，请妥善保管，分享前先检查网址参数。

## 构建与安装

当前版本为 **0.3.1 调试版**。仓库保留 Gradle Wrapper，APK 在本地生成。可用 Android Studio 打开项目根目录，也可以在命令行构建。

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

生成的安装包位于 `app/build/outputs/apk/debug/远波.apk`。可以复制到手机安装，也可以在设备已开启 USB 调试并授权后运行以下命令。

```sh
adb install -r "app/build/outputs/apk/debug/远波.apk"
```

覆盖安装需要新旧安装包签名一致。换电脑构建时，调试签名可能不同，建议先备份电台库。

## 开发与验证

项目使用 Kotlin、Jetpack Compose 和 Media3。[应用源码](app/src/main/java/dev/farwave/radio/)与[单元测试](app/src/test/java/dev/farwave/radio/)按功能组织。

| 文件 | 职责 |
| --- | --- |
| `MainActivity.kt`、`Panels.kt` | 窗口、手势、设置与电台管理 |
| `ReceiverSkin.kt` | 用 Canvas 绘制机身、显示区和按键，按尺寸和配色缓存静态机身 |
| `Thumbwheel.kt`、`Tuning.kt` | 绘制滚轮齿纹，计算滚动惯性和刻度吸附 |
| `RadioState.kt`、`RadioService.kt` | 选台、播放状态、后台媒体会话和定时关闭 |
| `Station.kt` | 内置电台、分组排序、导入导出与数据迁移 |

运行单元测试和 Android Lint 检查。

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

0.3.1 已在 Android 16 模拟器上验证应用名称、图标、电台排序，以及从 0.3.0 升级后保留收藏和上次选台。各直播源的实际播放、真机触感和长时间锁屏收听仍需实测。
