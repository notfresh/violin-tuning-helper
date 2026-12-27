# 开发文档 · 小提琴调音器

技术细节：架构、测试策略、构建方式、踩过的坑。
面向要改代码的人。普通用户看 [README.md](README.md)。

> **需求与规划见 [`docs/REQUIREMENTS.md`](docs/REQUIREMENTS.md)** ——
> 需求总表、用户原话对照、自动识别的可行性分析、方案取舍。
> 需求变了先改那里，再改代码。

## 环境要求

| 项 | 版本 |
|---|---|
| JDK | 17 |
| Android SDK | compileSdk 34 / build-tools 34.0.0 |
| Gradle | wrapper 自带 |
| AGP | 8.1.0 |
| minSdk / targetSdk | 24 / 34 |

```bash
export ANDROID_HOME=/root/android-sdk
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export PATH=$JAVA_HOME/bin:$PATH

echo "sdk.dir=$ANDROID_HOME" > local.properties   # 首次
```

## 构建与测试

```bash
./gradlew assembleDebug          # 出包
./gradlew testDebugUnitTest      # 跑单测
./gradlew recordPaparazziDebug   # 重生成界面截图(golden PNG)
./gradlew verifyPaparazziDebug   # 校验截图没变(视觉回归)
./scripts/sync-screenshots.sh    # 重新生成 README 用的 images/v<版本>/ 截图
```

APK 产物：`app/build/outputs/apk/debug/app-debug.apk`

## 架构

```
app/src/main/java/app/violintuner/
├── MainActivity.java       首页:自动/手动挡、权限、UI 更新
├── PracticeActivity.java   练习模式:选把位/手型/音、监听、偏差显示
├── PitchDetector.java      AudioRecord 采集 + 调 Yin,只报"听到了什么频率"
├── Yin.java                YIN 音高检测算法(独立类,便于测试)
├── TunerLogic.java         四弦频率、音分换算、准不准判定(纯逻辑)
├── FingerPosition.java     把位/手型/音的数据(全部由规则推导)
├── FingerShapeView.java    手指示意图自绘(靠拢的指头标绿)
├── TunerGaugeView.java     指针表盘自绘
├── LevelMeterView.java     电平条自绘
└── PracticeCalibration.java A4 基准(手动输入 / 空弦实测)
```

**分层原则：采集层只报"听到了什么频率"，判定层只管"准不准"。**
两者互不依赖，所以判定逻辑可以脱离设备单测。

### 核心常量

| 常量 | 值 | 出处 |
|---|---|---|
| 空弦频率 | G3 196.00 / D4 293.66 / A4 440.00 / E5 659.25 Hz | `TunerLogic` |
| 准音容差 | ±5 音分 | `TunerLogic.IN_TUNE_CENTS` |
| 认弦容差 | ±60 音分 | `TunerLogic` |
| YIN 频率上限 | 1400 Hz | `Yin.MAX_FREQ` |
| A4 手动输入范围 | 415~465 Hz | `PracticeCalibration` |

### 把位数据必须推导，不能手写

`FingerPosition` 里没有一张手写的音名表。规则：

1. 每根空弦是它自己对应大调音阶的第 1 级
2. 把位 = 1 指落在第几级（一把位=2，二把位=3，三把位=4，四把位=5）
3. 4 指依次落在连续四个音级

大调音阶相对偏移 `0,2,4,5,7,9,11,12`，唯一半音在第 3、4 级之间，于是：
一把位 2指与3指靠 / 二把位 1指与2指靠 / 三把位都不靠 / 四把位 3指与4指靠。

**手写必错** —— v2.4 的二把位和四把位数据就是手写的，两处都错了，
现在改成推导后不可能再错。

> 目前产品只开放一把位（`POSITION_FIRST_DEGREE = {2}`）。
> 要加把位，往那个数组里加个级数就行，其余自动推导。

## 测试

77 个单测，四类：

1. **`TunerLogicTest`** — 音分换算、四弦频率、准不准边界、认错弦提示
2. **`PitchDetectorTest`** — 直接测生产的 `Yin` 类，覆盖 20 个音 + 环境底噪扫描
   （含真实小提琴泛音频谱：基频 + 7 个泛音，验证不锁二倍频）
3. **`FingerPositionTest` / `PositionDerivationTest`** — 把位推导规则，
   逐弦断言"2指与3指靠"、"全音·半音·全音"、四弦关系一致
4. **`MainScreenTest`** — Paparazzi 在 JVM 上渲染真界面出 golden PNG，无需 emulator
5. **`PracticeCalibrationTest`** — A4 手动输入 / 实测 / 范围校验 / 目标频率换算
6. **`SilenceThresholdTest`** — 静音门限量纲回归（见下方"历史 bug"）

### 为什么用 Paparazzi

layoutlib 在 JVM 上跑，能渲染出**真实的 Android 布局**（不是手画的示意图），
不需要 emulator、不需要真机。CI 上也跑得动。

```bash
./gradlew recordPaparazziDebug    # 更新 golden
./gradlew verifyPaparazziDebug    # 校验没被改坏
```

截图产物在 `app/src/test/snapshots/images/`，再由 `scripts/sync-screenshots.sh`
按版本号同步到 `images/v<版本>/` 给 README 用。

## CI：自动发布 Release

`.github/workflows/release.yml` —— 推 `v*` tag 触发：

1. checkout（`fetch-depth: 0`，否则 `git describe` 拿不到 tag）
2. JDK 17 + Gradle 缓存
3. 用 **runner 预装的 Android SDK**（不要用 `setup-android`，它拉下来的
   sdkmanager 会报 `Failed to find package 'tools'`；且 runner 的 sdkmanager
   不在 PATH 里，得用绝对路径 `$ANDROID_HOME/cmdline-tools/*/bin/sdkmanager`）
4. `assembleDebug` + `testDebugUnitTest`
5. 从 `app/build.gradle` 读版本号，重命名 APK
6. `gh release upload` 挂到 Release（用仓库自带的 `GITHUB_TOKEN`，不用配密钥）

> 注意：删 tag 会把关联的 Release 降级成 Draft，Draft 对外不可见（下载 404）。
> 要改已发布的版本，用 `gh release edit --draft=false` 取消草稿，
> 或者删掉 Release 重建。

## 历史 bug（已修，留作提醒）

### v1.0 完全没反应

音频数据已归一化到 ±1，RMS 最大值 1.0，但静音门限写成了 `700`
（PCM 原始幅度的量级）→ 每一帧都被判成静音，界面永远停在"请拨动琴弦"。

**教训：量纲要跟数据流的实际范围对齐。** 现在门限是 `0.008`（≈ -42dB），
并由 `SilenceThresholdTest` 锁死。

### 麦克风错误被吞掉

`catch (Exception ignored)` 把 AudioRecord 异常全吃了，表现为"App 没反应"。
现在错误直接显示在界面上，可以复制走。

### 采样率不支持就退出

44100Hz 不被支持时直接罢工。现在依次降级 44100 → 22050 → 16000。

### 表盘用固定像素绘制

`TunerGaugeView` 原来写死 px，在 xhdpi/xxhdpi 真机上会错位 —— Paparazzi
测不出来（它固定 density）。现在改成按控件实际尺寸等比缩放，dp 基准 460×118。

## 权限

只有 `RECORD_AUDIO`。不申请麦克风权限就无法识别音高。

## 已知限制

- 真机行为未在本机验证过（`adb devices` 为空，无设备）
- Release 是 debug 签名，没有自己的发布 keystore
- 练习模式目前只开放一把位
