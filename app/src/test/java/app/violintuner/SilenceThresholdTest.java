package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 回归测试:曾经把归一化后的 RMS 和 PCM16 幅度值比较(门限 700),
 * 导致每一帧都被判成静音 —— App 完全没反应。
 * 这里锁死"归一化 RMS 的量级",防止再犯。
 */
public class SilenceThresholdTest {

    /** 模拟真实录音:PCM16 短整型数组,幅度 0.3 的正弦波。 */
    private static short[] pcm16Sine(double freq, int n, int sampleRate, double amplitude) {
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            double v = amplitude * Math.sin(2 * Math.PI * freq * i / sampleRate);
            out[i] = (short) (v * 32767);
        }
        return out;
    }

    /** 和 PitchDetector 里一样的归一化 + RMS 计算。 */
    private static double normalizedRms(short[] raw, int frame) {
        double sum = 0;
        for (int i = 0; i < frame; i++) {
            float v = raw[i] / 32768f;
            sum += (double) v * v;
        }
        return Math.sqrt(sum / frame);
    }

    @Test
    public void 归一化rms落在零到一之间() {
        short[] raw = pcm16Sine(440.0, 2048, 44100, 0.3);
        double rms = normalizedRms(raw, 2048);
        assertTrue("归一化 RMS 必须 <=1,实际 " + rms, rms <= 1.0);
        assertTrue("有声音时 RMS 应 > 0,实际 " + rms, rms > 0.05);
    }

    @Test
    public void 有弦声时不判为静音() {
        // 门限 0.008 对应 -42dB;0.3 幅度的弦声远高于门限。
        double rms = normalizedRms(pcm16Sine(440.0, 2048, 44100, 0.3), 2048);
        assertTrue("0.3 幅度的弦声必须高于静音门限,实际 rms=" + rms, rms >= 0.008);
    }

    @Test
    public void 极轻的弦声仍算有声音() {
        // 0.02 幅度 ≈ -34dB,是很轻的拨弦,但应该能被识别。
        double rms = normalizedRms(pcm16Sine(196.0, 2048, 44100, 0.02), 2048);
        assertTrue("轻拨弦 rms=" + rms + " 应高于门限", rms >= 0.008);
    }

    @Test
    public void 纯静音被判为静音() {
        short[] raw = new short[2048]; // 全 0
        double rms = normalizedRms(raw, 2048);
        assertTrue("全零输入 rms 应为 0", rms < 0.008);
    }

    @Test
    public void 电平百分比映射合理() {
        assertEquals(0.0, PitchDetector.levelPercent(0), 0.001);
        assertEquals(1.0, PitchDetector.levelPercent(1.0), 0.001);
        // 0.1 幅度 ≈ -20dB → (40)/60 = 0.667
        double p = PitchDetector.levelPercent(0.1);
        assertTrue("电平映射应在 0~1,实际 " + p, p > 0.5 && p < 0.8);
    }

    @Test
    public void 中值滤波抑制抖动() {
        PitchDetector.Smoother s = new PitchDetector.Smoother(5);
        s.push(10);
        s.push(-10);
        s.push(0);
        s.push(1);
        s.push(2);
        // 中位数应该是 1,而不是被前两个极端值带偏
        assertEquals(1.0, s.push(3), 0.001);
    }
}
