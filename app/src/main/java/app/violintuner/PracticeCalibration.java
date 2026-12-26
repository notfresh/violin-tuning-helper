package app.violintuner;

/**
 * 练习模式的音高基准。
 *
 * 基准来源有两种:
 * - **手动输入**(主):用户直接填 A4 的频率。不用安静环境、不用拉弦,
 *   知道多少就填多少。
 * - **拉空弦实测**(备用):在安静环境拉一次 A 弦空弦,App 用实测频率定基准。
 *   噪音大时容易失败,所以只作为辅助手段。
 *
 * 有了基准后,所有音都按它判定,只反映**手指位置**准不准,
 * 而不是"你的琴和标准音差多少"。
 */
public final class PracticeCalibration {

    /** A4 基准的合理取值范围(Hz)。真实小提琴大致 435~445,放宽到 415~465。 */
    public static final double A4_MIN = 415.0;
    public static final double A4_MAX = 465.0;

    /** 基准来源。 */
    public enum Source {
        /** 默认 A=440,没设置过。 */
        DEFAULT,
        /** 用户手动输入。 */
        MANUAL,
        /** 拉空弦实测得到。 */
        MEASURED
    }

    private double a4 = 440.0;
    private Source source = Source.DEFAULT;

    /**
     * 判断输入的频率是否是合理的 A4 基准。
     *
     * 挡的是"乱填":填 300 或 2000 会让 20 个音全部判错,还没任何提示。
     */
    public static boolean isValidA4(double freq) {
        return freq >= A4_MIN && freq <= A4_MAX;
    }

    /**
     * 判断实测频率是否**像 A 弦空弦**。
     *
     * 挡的是"拉弦校准时拉错弦":拉了 D 弦(294Hz)或 E 弦(659Hz),
     * 直接拿来当 A4 基准会让后面 20 个音全部判错,而且界面不报任何错。
     */
    public static boolean isPlausibleA4(double measuredFreq) {
        if (measuredFreq <= 0) {
            return false;
        }
        double cents = Math.abs(TunerLogic.centsOff(measuredFreq, 440.0));
        return cents <= TunerLogic.MATCH_WINDOW_CENTS;
    }

    /**
     * 手动设置 A4 基准。
     *
     * @param a4Freq A4 频率,必须在 {@link #A4_MIN}~{@link #A4_MAX} 之间
     * @throws IllegalArgumentException 超出范围
     */
    public void setManualA4(double a4Freq) {
        if (!isValidA4(a4Freq)) {
            throw new IllegalArgumentException(
                    "A4 基准应在 " + A4_MIN + "~" + A4_MAX + " Hz,收到 " + a4Freq);
        }
        a4 = a4Freq;
        source = Source.MANUAL;
    }

    /**
     * 用实测的空弦频率校准。
     *
     * @param measuredOpenFreq 实测的空弦频率(Hz)
     * @param a4Offset         该空弦相对 A4 的半音数(见 {@link FingerPosition.HandShape#a4Offset})
     */
    public void calibrate(double measuredOpenFreq, int a4Offset) {
        a4 = measuredOpenFreq / Math.pow(2, a4Offset / 12.0);
        source = Source.MEASURED;
    }

    /** 重新校准:回到 A=440 的未校准状态。 */
    public void reset() {
        a4 = 440.0;
        source = Source.DEFAULT;
    }

    public boolean isCalibrated() {
        return source != Source.DEFAULT;
    }

    /** 当前 A4 基准频率。 */
    public double a4() {
        return a4;
    }

    /** 基准来源。 */
    public Source source() {
        return source;
    }

    /**
     * 某手型某音的参考频率。
     *
     * @param shape     手型
     * @param noteIndex 音在 hand shape 里的下标(0 = 空弦)
     */
    public double reference(FingerPosition.HandShape shape, int noteIndex) {
        int semitonesFromA4 = shape.a4Offset + shape.notes[noteIndex].semitones;
        return FingerPosition.frequency(a4, semitonesFromA4);
    }
}
