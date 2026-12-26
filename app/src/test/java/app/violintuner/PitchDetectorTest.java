package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * YIN 测音高算法的离线验证:合成已知频率的波形,看能不能测回来。
 *
 * 关键覆盖点:**小提琴是泛音丰富的**,不能只测纯正弦波 ——
 * 曾经只测纯正弦,结果真机上泛音可能把算法带到二倍频。
 */
public class PitchDetectorTest {

    private static final int SR = 44100;
    private static final int FRAME = 2048;
    private static final int MAX_LAG = 620;
    private static final int MIN_LAG = 40;

    /** 和 PitchDetector.estimate 同一套实现(仅测试用)。 */
    private static double estimate(float[] x) {
        float[] diff = new float[MAX_LAG + 1];
        for (int tau = 1; tau <= MAX_LAG; tau++) {
            double sum = 0;
            int limit = FRAME - tau;
            for (int j = 0; j < limit; j++) {
                double d = x[j] - x[j + tau];
                sum += d * d;
            }
            diff[tau] = (float) sum;
        }
        diff[0] = 1f;
        double running = 0;
        for (int tau = 1; tau <= MAX_LAG; tau++) {
            running += diff[tau];
            diff[tau] = (float) (diff[tau] * tau / running);
        }
        int tauEstimate = -1;
        for (int tau = 2; tau < MAX_LAG; tau++) {
            if (diff[tau] < 0.15f) {
                while (tau + 1 < MAX_LAG && diff[tau + 1] < diff[tau]) {
                    tau++;
                }
                tauEstimate = tau;
                break;
            }
        }
        if (tauEstimate < 0) {
            float min = Float.MAX_VALUE;
            int minIndex = -1;
            for (int tau = 2; tau < MAX_LAG; tau++) {
                if (diff[tau] < min) {
                    min = diff[tau];
                    minIndex = tau;
                }
            }
            if (minIndex < 0 || min > 0.6f) {
                return -1;
            }
            tauEstimate = minIndex;
        }
        double betterTau = tauEstimate;
        int left = Math.max(1, tauEstimate - 1);
        int right = Math.min(MAX_LAG, tauEstimate + 1);
        if (left != tauEstimate && right != tauEstimate) {
            double s0 = diff[left];
            double s1 = diff[tauEstimate];
            double s2 = diff[right];
            double denom = 2 * (2 * s1 - s2 - s0);
            if (denom != 0) {
                betterTau = tauEstimate + (s2 - s0) / denom;
            }
        }
        if (betterTau < MIN_LAG) {
            return -1;
        }
        return SR / betterTau;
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
}
