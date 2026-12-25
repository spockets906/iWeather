# iWeather

一款参考 iOS 天气视觉与动态背景效果实现的 Android 天气应用，基于 Kotlin + Jetpack Compose 与 OpenGL ES 3.0 开发。

## 功能特性

- 动态天气背景：OpenGL ES 3.0 渲染云层、降水、星空、日月与闪电等效果，支持毛玻璃 / 液态玻璃质感卡片
- 多数据源：默认使用 [Open-Meteo](https://open-meteo.com/)（无需 Key），支持切换小米天气，以及填入自己的 Token 使用彩云天气
- 城市管理与定位：支持 GPS 定位、搜索添加/收藏城市、多城市天气概览
- 详尽天气信息：逐小时/逐日预报、空气质量、降水、风力、湿度、能见度、月相与日出日落等卡片

## 截图

| 晴天 | 雨天 | 多云 |
| --- | --- | --- |
| ![晴天](docs/screenshots/01-clear-day.png) | ![雨天](docs/screenshots/02-rain.png) | ![多云](docs/screenshots/03-partly-cloudy.png) |

| 阴天 | 雷雨 | 夜间晴天 |
| --- | --- | --- |
| ![阴天](docs/screenshots/04-overcast.png) | ![雷雨](docs/screenshots/05-thunderstorm.png) | ![夜间晴天](docs/screenshots/06-clear-night.png) |

## 构建与运行

环境要求：Android Studio（或 JDK 21 命令行环境）、Android SDK 36.1。

1. 克隆仓库并用 Android Studio 打开，或在根目录执行：
   ```bash
   ./gradlew assembleDebug
   ```
2. Debug 包无需签名配置即可直接构建安装。

### Release 签名（可选）

仓库不包含签名密钥。如需自行构建签名 Release 包，请在项目根目录创建 `keystore.properties`（该文件已被 `.gitignore` 忽略）：

```properties
storeFile=keystore/release.jks
storePassword=你的仓库密码
keyAlias=你的别名
keyPassword=你的密钥密码
```

未配置 `keystore.properties` 时，Release 构建将不会签名。

## 数据来源与版权说明

- 代码基于 [MIT License](LICENSE) 开源。
- 天气数据来自 Open-Meteo、小米天气或彩云天气（彩云需用户自行提供 API Token），接口版权归各自服务方所有。
- 项目中的云层贴图与部分天气场景参数提取自 Apple 天气（WeatherUI），仅供个人学习与技术研究使用，相关素材版权归 Apple 所有，不包含在 MIT 许可证授权范围内。请勿将本项目直接上架应用商店。
