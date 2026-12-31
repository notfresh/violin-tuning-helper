package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * YIN 测音高算法的离线验证:合成已知频率的波形,看能不能测回来。
 *
 * 关键覆盖点:**小提琴是泛音丰富的**,不能只测纯正弦波 ——
 * 曾经只测纯正弦,结果真机上泛音可能把算法带到二倍频。
 *
 * 注意:这里用的是生产代码 {@link Yin},不是另抄一份 ——
 * 之前测试里抄了一份 YIN,lag 常量还是旧的 1100Hz 范围,
 * 改识别上限时测试根本不会报警。
 */
public class PitchDetectorTest {

    private static final int SR = 44100;
    private static final int FRAME = 2048;
    private static final double MIN_FREQ = 71.0;
    private static final double MAX_FREQ = 1400.0;

    /** 和生产代码完全一致的 YIN 实例。 */
    private static Yin yin() {
        return new Yin(FRAME, SR, MIN_FREQ, MAX_FREQ);
    }

    private static double estimate(float[] x) {
        return yin().estimate(x);
    }

    private static float[] sine(double freq, int n) {
        float[] x = new float[n];
        for (int i = 0; i < n; i++) {
            x[i] = (float) (0.3 * Math.sin(2 * Math.PI * freq * i / SR));
        }
        return x;
    }

    /** 小提琴频谱:基频 + 一串泛音(经验强度比)。 */
    private static float[] violin(double freq, double[] harmonics, double noiseAmp, long seed) {
        float[] x = new float[FRAME];
        for (int i = 0; i < FRAME; i++) {
            double v = 0;
            for (int k = 0; k < harmonics.length; k++) {
                v += harmonics[k] * Math.sin(2 * Math.PI * (k + 1) * freq * i / SR);
            }
            x[i] = (float) (0.3 * v);
        }
        if (noiseAmp > 0) {
            java.util.Random rnd = new java.util.Random(seed);
            for (int i = 0; i < FRAME; i++) {
                x[i] += (float) (rnd.nextGaussian() * noiseAmp);
            }
        }
        return x;
    }

    @Test
    public void 测出标准A四四百四十赫兹() {
        double detected = estimate(sine(440.0, 2048));
        assertTrue("detected=" + detected, Math.abs(detected - 440.0) < 1.0);
    }

    @Test
    public void 测出四根弦各自频率() {
        double[] targets = {659.25, 440.0, 293.66, 196.0};
        for (double t : targets) {
            double detected = estimate(sine(t, 2048));
            assertTrue("target=" + t + " detected=" + detected,
                    Math.abs(detected - t) < 1.5);
        }
    }

    @Test
    public void 偏高三十音分也能分辨() {
        double target = 440.0;
        double sharp = target * Math.pow(2, 30.0 / 1200);
        double detected = estimate(sine(sharp, 2048));
        double cents = TunerLogic.centsOff(detected, target);
        assertEquals(30.0, cents, 2.0);
    }

    @Test
    public void 偏低二十音分也能分辨() {
        double target = 293.66;
        double flat = target * Math.pow(2, -20.0 / 1200);
        double detected = estimate(sine(flat, 2048));
        double cents = TunerLogic.centsOff(detected, target);
        assertEquals(-20.0, cents, 2.0);
    }

    @Test
    public void 纯噪音测不出音高() {
        float[] noise = new float[2048];
        java.util.Random rnd = new java.util.Random(42);
        for (int i = 0; i < noise.length; i++) {
            noise[i] = (float) (rnd.nextGaussian() * 0.05);
        }
        assertEquals(-1.0, estimate(noise), 0.001);
    }

    // ---- 以下是真实小提琴频谱的回归覆盖 ----

    @Test
    public void 小提琴泛音频谱仍锁基频不锁二倍频() {
        double[] harmonics = {1.0, 0.6, 0.45, 0.3, 0.2, 0.12, 0.08, 0.05};
        double[] targets = {659.25, 440.0, 293.66, 196.0};
        for (double t : targets) {
            double detected = estimate(violin(t, harmonics, 0, 1));
            assertTrue("target=" + t + " detected=" + detected + " (疑似锁到谐波)",
                    Math.abs(detected - t) < 2.0);
        }
    }

    @Test
    public void 小提琴加环境底噪仍锁基频() {
        double[] harmonics = {1.0, 0.6, 0.45, 0.3, 0.2, 0.12, 0.08, 0.05};
        double[] targets = {659.25, 440.0, 293.66, 196.0};
        for (double t : targets) {
            double detected = estimate(violin(t, harmonics, 0.01, 7));
            assertTrue("target=" + t + " detected=" + detected,
                    Math.abs(detected - t) < 2.0);
        }
    }

    @Test
    public void 二次谐波比基频还强时仍锁基频() {
        // 极端情况:二倍频比基频更响,算法不能被带跑
        double[] harmonics = {0.35, 1.0, 0.5, 0.3, 0.2, 0.1};
        double[] targets = {659.25, 440.0, 293.66, 196.0};
        for (double t : targets) {
            double detected = estimate(violin(t, harmonics, 0, 3));
            assertTrue("target=" + t + " detected=" + detected,
                    Math.abs(detected - t) < 2.0);
        }
    }

    // ---- 把位扩展的关键覆盖:80 个音全部要能识别 ----

    @Test
    public void 识别上限覆盖四把位最高音() {
        Yin y = yin();
        assertTrue("识别上限必须高于 E6=1318.5Hz,实际=" + y.maxFreq(),
                y.maxFreq() > 1318.5);
    }

    @Test
    public void 全部四十个音都能识别且误差够小() {
        double[] harmonics = {1.0, 0.6, 0.45, 0.3, 0.2, 0.12, 0.08, 0.05};
        Yin y = yin();
        int checked = 0;
        double worstCents = 0;
        String worstInfo = "";
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            for (FingerPosition.HandShape shape : pos.shapes) {
                for (FingerPosition.Note note : shape.notes) {
                    double target = FingerPosition.frequency(440.0,
                            shape.a4Offset + note.semitones);
                    double detected = y.estimate(violin(target, harmonics, 0, 11));
                    assertTrue(pos.name + " " + shape.stringName + " "
                                    + note.name + " 识别失败(detected=" + detected + ")",
                            detected > 0);
                    double cents = TunerLogic.centsOff(detected, target);
                    if (Math.abs(cents) > Math.abs(worstCents)) {
                        worstCents = cents;
                        worstInfo = pos.name + " " + shape.stringName + " " + note.name;
                    }
                    checked++;
                }
            }
        }
        assertEquals("应检查 40 个音", 40, checked);
        assertTrue("最大误差 " + worstCents + " 音分 @ " + worstInfo
                        + " (需 < 5 音分)",
                Math.abs(worstCents) < 5.0);
    }

    @Test
    public void 全部四十个音加环境底噪仍能识别() {
        double[] harmonics = {1.0, 0.6, 0.45, 0.3, 0.2, 0.12, 0.08, 0.05};
        Yin y = yin();
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            for (FingerPosition.HandShape shape : pos.shapes) {
                for (FingerPosition.Note note : shape.notes) {
                    double target = FingerPosition.frequency(440.0,
                            shape.a4Offset + note.semitones);
                    double detected = y.estimate(violin(target, harmonics, 0.01, 13));
                    assertTrue(pos.name + " " + shape.stringName + " "
                                    + note.name + " 有底噪时识别失败(detected=" + detected + ")",
                            detected > 0);
                    double cents = TunerLogic.centsOff(detected, target);
                    assertTrue(pos.name + " " + shape.stringName + " " + note.name
                                    + " 误差 " + cents + " 音分过大",
                            Math.abs(cents) < 5.0);
                }
            }
        }
    }
}
