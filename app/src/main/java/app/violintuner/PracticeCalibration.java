package app.violintuner;

/**
 * 练习模式的音高基准。
 *
 * 做法:用户拉一次空弦,App 用实测频率定出整把琴的 A4 基准 —— 这样
 * A=437 或 A=443 的琴都判得准,不会满屏都是"偏高"。
 * 之后所有音都按这个基准判定,只反映**手指位置**准不准。
 *
 * 不做持久化:每次开 App 重新校准一次即可(就多拉一下空弦)。
 */
public final class PracticeCalibration {

    /** A4 基准频率。未校准时按 440。 */
    private double a4 = 440.0;
    private boolean calibrated;

    /**
     * 用实测的空弦频率校准。
     *
     * @param measuredOpenFreq 实测的空弦频率(Hz)
     * @param a4Offset         该空弦相对 A4 的半音数(见 {@link FingerPosition.HandShape#a4Offset})
     */
    public void calibrate(double measuredOpenFreq, int a4Offset) {
        a4 = measuredOpenFreq / Math.pow(2, a4Offset / 12.0);
        calibrated = true;
    }

    /** 重新校准:回到 A=440 的未校准状态。 */
    public void reset() {
        a4 = 440.0;
        calibrated = false;
    }

    public boolean isCalibrated() {
        return calibrated;
    }

    /** 当前 A4 基准频率。 */
    public double a4() {
        return a4;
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
