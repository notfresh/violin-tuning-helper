package app.violintuner;

/**
 * YIN 音高检测算法(纯计算,不依赖 Android,可直接单测)。
 *
 * 单独成类是刻意的:**生产代码和测试必须用同一份实现**。
 * 之前测试里抄了一份 YIN,常量(MAX_LAG/MIN_LAG)还是旧的 1100Hz 范围,
 * 结果测试根本没验证生产路径 —— 改上限也不会有测试报警。
 *
 * 算法:差分函数 → 归一化 → 绝对阈值取谷 → 抛物线插值。
 */
public final class Yin {

    /** YIN 绝对阈值,越小越严格。 */
    public static final float THRESHOLD = 0.15f;

    /** 找不到明显周期时的兜底阈值(归一化差分值)。 */
    private static final float FALLBACK_MAX = 0.6f;

    private final int frameSize;
    private final int sampleRate;
    private final int minLag;
    private final int maxLag;
    private final float[] diff;

    public Yin(int frameSize, int sampleRate, double minFreq, double maxFreq) {
        this.frameSize = frameSize;
        this.sampleRate = sampleRate;
        this.minLag = Math.max(2, (int) (sampleRate / maxFreq));
        this.maxLag = Math.min((int) (sampleRate / minFreq), frameSize / 2);
        this.diff = new float[maxLag + 1];
    }

    /** 最低可识别频率(Hz)。 */
    public double minFreq() {
        return sampleRate / (double) maxLag;
    }

    /** 最高可识别频率(Hz)。 */
    public double maxFreq() {
        return sampleRate / (double) minLag;
    }

    /**
     * 检测基频。
     *
     * @return 频率(Hz);检测失败返回 -1
     */
    public double estimate(float[] x) {
        for (int tau = 1; tau <= maxLag; tau++) {
            double sum = 0;
            int limit = frameSize - tau;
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
            if (diff[tau] < THRESHOLD) {
                while (tau + 1 < maxLag && diff[tau + 1] < diff[tau]) {
                    tau++;
                }
                tauEstimate = tau;
                break;
            }
        }
        if (tauEstimate < 0) {
            float min = Float.MAX_VALUE;
            int minIndex = -1;
            for (int tau = 2; tau < maxLag; tau++) {
                if (diff[tau] < min) {
                    min = diff[tau];
                    minIndex = tau;
                }
            }
            if (minIndex < 0 || min > FALLBACK_MAX) {
                return -1;
            }
            tauEstimate = minIndex;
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

        if (betterTau < minLag) {
            return -1;
        }
        return sampleRate / betterTau;
    }
}
