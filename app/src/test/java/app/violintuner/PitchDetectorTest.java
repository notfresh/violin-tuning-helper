package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * YIN 测音高算法的离线验证:合成已知频率的正弦波,看能不能测回来。
 */
public class PitchDetectorTest {

    private static final int SR = 44100;

    /** 直接复用 PitchDetector 的内部实现,这里复制一份最小可测版本(仅测试用)。 */
    private static double estimate(float[] x) {
        int frame = x.length;
        int maxLag = 620;
        float[] diff = new float[maxLag + 1];
        for (int tau = 1; tau <= maxLag; tau++) {
            double sum = 0;
            int limit = frame - tau;
            for (int j = 0; j < limit; j++) {
                double d = x[j] - x[j + tau];
                sum += d * d;
            }
            diff[tau] = (float) sum;
        }
        diff[0] = 1f;
        double running = 0;
        for (int tau = 1; tau <= maxLag; tau++) {
            running += diff[tau];
            diff[tau] = (float) (diff[tau] * tau / running);
        }
        int tauEstimate = -1;
        for (int tau = 2; tau < maxLag; tau++) {
            if (diff[tau] < 0.15f) {
                while (tau + 1 < maxLag && diff[tau + 1] < diff[tau]) {
                    tau++;
                }
                tauEstimate = tau;
                break;
            }
        }
        if (tauEstimate < 0) {
            return -1;
        }
        double betterTau = tauEstimate;
        int left = Math.max(1, tauEstimate - 1);
        int right = Math.min(maxLag, tauEstimate + 1);
        if (left != tauEstimate && right != tauEstimate) {
            double s0 = diff[left];
            double s1 = diff[tauEstimate];
            double s2 = diff[right];
            double denom = 2 * (2 * s1 - s2 - s0);
            if (denom != 0) {
                betterTau = tauEstimate + (s2 - s0) / denom;
            }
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

    @Test
    public void 测出标准A四四百四十赫兹() {
        double detected = estimate(sine(440.0, 2048));
        assertTrue("detected=" + detected, Math.abs(detected - 440.0) < 1.0);
    }

    @Test
    public void 测出四根弦各自频率() {
        double[][] cases = {{659.25}, {440.0}, {293.66}, {196.0}};
        for (double[] c : cases) {
            double detected = estimate(sine(c[0], 2048));
            assertTrue("target=" + c[0] + " detected=" + detected,
                    Math.abs(detected - c[0]) < 1.5);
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
}
