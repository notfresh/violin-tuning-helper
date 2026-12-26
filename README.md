# 小提琴调音器 (Violin Tuner)

小提琴四根空弦 **G3 / D4 / A4 / E5** 的实时调音 App。选弦 → 拨弦 → 看指针偏左偏右。

<p align="center">
  <img src="app/src/test/snapshots/images/app.violintuner_MainScreenTest_mainScreen_inTune.png" width="260" alt="已调准">
  <img src="app/src/test/snapshots/images/app.violintuner_MainScreenTest_mainScreen_low.png" width="260" alt="偏低">
</p>

## 功能

**两种挡位**（左下角按钮切换）：

- **自动挡（默认）** — 不用选弦，拨哪根弦 App 自动认出；**打开就自动开始聆听**
- **手动挡** — 四个按钮 E/A/D/G 自己选弦，选中的变绿

共同能力：

- 麦克风实时测音高（YIN / 归一化自相关），44100Hz 起，自动降级 22050 / 16000
- 指针式音分表：-50（偏低）→ 0（准）→ +50（偏高），中间绿色区间是容差带
- 判定容差 **±5 音分**，超出显示"偏高/偏低 N 音分"
- 手动挡下拨错弦会提示"听起来像 X，点对应按钮切换"
- 电平条：告诉你麦克风到底有没有拾到声音（排查问题第一个看它）
- 深色模式自适应

> **需求与规划见 [`docs/REQUIREMENTS.md`](docs/REQUIREMENTS.md)** ——
> 需求总表、Phase 2「自动识别 EADG」的可行性分析（已验证非推测）、三方案取舍。

## 标准频率(A4 = 440Hz)

| 弦 | 频率 |
|---|---|
| E5 | 659.25 Hz |
| A4 | 440.00 Hz |
| D4 | 293.66 Hz |
| G3 | 196.00 Hz |

## 编译

```bash
export ANDROID_HOME=/root/android-sdk
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64
export PATH=$JAVA_HOME/bin:$PATH

echo "sdk.dir=$ANDROID_HOME" > local.properties   # 首次

./gradlew assembleDebug          # 出包
./gradlew testDebugUnitTest      # 跑单测
./gradlew recordPaparazziDebug   # 重生成界面截图(golden PNG)
```

APK 产物:`app/build/outputs/apk/debug/app-debug.apk`

## 项目结构

```
app/src/main/java/app/violintuner/
├── MainActivity.java      界面装配、权限、UI 更新
├── PitchDetector.java     麦克风采集 + YIN 测音高(不认识"准不准")
├── TunerLogic.java        四弦频率、音分换算、准不准判定(纯逻辑,可单测)
├── TunerGaugeView.java    指针表盘自绘
└── LevelMeterView.java    电平条自绘
```

分层原则:**采集层只报"听到了什么频率"**,判定层只管"准不准"。两者不互相依赖,所以判定逻辑可以脱离设备单测。

## 测试

24 个单测,三类:

1. `TunerLogicTest` — 音分换算、四弦频率、准不准边界、认错弦提示
2. `PitchDetectorTest` — YIN 算法,含**真实小提琴泛音频谱**(基频 + 7 个泛音),验证不锁二倍频
3. `SilenceThresholdTest` — 静音门限量纲回归(见下方"历史 bug")
4. `MainScreenTest` — Paparazzi 在 JVM 上渲染真界面出 golden PNG,无需 emulator

## 历史 bug(已修,留作提醒)

**v1.0 完全没反应**:音频数据已归一化到 ±1,RMS 最大值 1.0,但静音门限写成了 `700`
(PCM 原始幅度的量级)→ 每一帧都被判成静音,界面永远停在"请拨动琴弦"。

教训:**量纲要跟数据流的实际范围对齐**。现在门限是 `0.008`(≈ -42dB),
并由 `SilenceThresholdTest` 锁死。

## 权限

只有 `RECORD_AUDIO`。不申请麦克风权限就无法识别音高。
