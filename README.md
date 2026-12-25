# 远波 · R-03 · 0.3.1

Android 8.0 及以上的竖屏网络收音机。当前版本为个人试用的调试版，使用 Kotlin、Jetpack Compose 与 Media3。应用在本地保存电台，不需要注册或自建服务器。

## 日常操作

- 打开时显示上次选台和当地时间。橙色电源键开始或停止播放，长按可设置定时关闭。手机音量键控制音量。
- 横滑金属滚轮预览，松手停稳后切台，快速拨动后可以再次按住刹停。左右箭头可单步切台。刻度数字是当前波段内的序号。
- 第二键选择全部、收藏或分组。星标键切换当前台的收藏状态。按最右侧列表键或点玻璃面板打开电台列表。长按列表键打开设置。
- 设置中可切换炭黑和象牙白、调整触觉反馈、切换全屏及播放常亮。默认开启沉浸式全屏，常亮默认关闭。从屏幕边缘向内滑动可临时唤出系统栏。
- 列表中可以添加、搜索、编辑、删除电台，也可以从系统文件选择器导入并将电台库备份为 JSON。若内置电台被删除，可在设置中补回。
- 开始播放后可退到桌面，通过系统媒体会话暂停或恢复。首次启动不会自动播放。

## 中国波段

按底部第二个按键，选择「中国」。该波段预设中国之声、经济之声、北京新闻广播、长三角之声、江苏故事广播、浙江之声、浙江交通之声、湖南交通广播和广东新闻广播。显示北京时间。全部电台中「中国」分组排在最前面，其余电台保持原有顺序。首次安装默认选中中国之声，升级时保留上次选台。

首次升级时按直播地址合并新增项，保留同一地址的自定义名称、分组及收藏。之后手动删除的电台不会在重启时自动恢复。直播入口使用 cnr.cn 域名的 HTTPS HLS 地址，地方台由播放器解析动态子清单。已检查清单更新和分片响应头，尚未逐台试听。

## 电台导入

直接添加 HTTP 或 HTTPS 直播地址，优先使用 HTTPS。普通网页地址不能直接播放。HLS 请添加在线 .m3u8 地址。导入本地列表时使用 UTF-8 编码的 M3U、PLS、每行一个网址的 TXT 或下列 JSON。单次文件和保存后的电台库各限 2 MiB。

```json
{
  "stations": [
    {
      "name": "示例台",
      "url": "https://example.org/live.m3u8",
      "city": "上海",
      "zone": "Asia/Shanghai",
      "group": "中文",
      "favorite": true
    }
  ]
}
```

示例网址仅说明格式。只要求 url 字段，时区为空则使用手机时间。相同地址保留本机名称和分组，合并收藏标记。备份包含完整网址和可能存在的令牌，请妥善保存。使用自己有权访问的内容。

预设台地址参考 [WNYC](https://prod.wnyc.org/audio-other-formats/)、[Deutschlandradio](https://www.deutschlandradio.de/streamingdienste-100.html) 和 [ABC Pacific](https://www.abc.net.au/pacific/ways-to-listen) 的公开收听说明。节目由电台直接提供，网络与地区可能影响可用性。

## 开发

Windows 下配置 JDK 17 或 21、Android SDK 35 和 Build Tools 35.0.0，设置 ANDROID_HOME 或在 local.properties 填写本机 sdk.dir。使用 Android Studio 打开项目根目录，或运行以下命令。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

构建产物位于 `app/build/outputs/apk/debug/远波.apk`。源码位于 `app/src/main/java/dev/farwave/radio/`。

- ReceiverSkin.kt 定义机身、显示区、按键和配色。两款皮肤都使用 Canvas 绘制，静态机身按尺寸和配色缓存。参考稿、模拟器截图及操作录屏保存在 design/farwave/v2/。
- MainActivity.kt 负责窗口、手势、反馈与设置。Tuning.kt 计算角度、惯性和吸附。Thumbwheel.kt 实时投影 132 条金属齿纹，按表面朝向计算明暗，停稳后保留角度。
- RadioState.kt 与 RadioService.kt 处理播放状态、媒体会话和定时器。Station.kt 处理电台数据与导入导出。Panels.kt 是电台管理界面。
- 0.2.0 在 Android 16 Pixel 9a 模拟器上检查了两款外观、调台、全屏和定时设置。0.1.0 使用本地静音流验证过后台播放，0.2.0 尚未复测播放。预设电台的实际网络可用性、HLS 播放、真机触感与长时间锁屏收听尚待实测。
