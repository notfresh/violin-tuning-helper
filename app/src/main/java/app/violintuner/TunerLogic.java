package app.violintuner;

/**
 * 小提琴四根空弦的标准音高(A4 = 440Hz 基准)。
 * 纯数据 + 纯计算,不依赖 Android,便于单测。
 *
 * 分层:这里只管"准不准 / 这是哪根弦",不认识麦克风。
 */
public final class TunerLogic {

    /** 判定为"准"的音分容差(±5 音分)。 */
    public static final int IN_TUNE_CENTS = 5;

    /**
     * 认定"这就是这根弦"的合理偏差范围(±60 音分,约半个半音)。
     * 超出这个范围说明听到的音不太像小提琴的四根弦。
     *
     * 为什么是 60:比"准"的容差(±5)宽 12 倍,能容纳调音过程中的明显跑调;
     * 又远小于 350 音分(两根弦的中点),所以永远不会认错弦。
     */
    public static final int MATCH_WINDOW_CENTS = 60;

    /** 一根弦。 */
    public static final class Note {
        public final String name;
        public final double freq;

        Note(String name, double freq) {
            this.name = name;
            this.freq = freq;
        }
    }

    /** 从高到低排列:E5 A4 D4 G3。 */
    public static final Note[] NOTES = {
            new Note("E", 659.25),
            new Note("A", 440.00),
            new Note("D", 293.66),
            new Note("G", 196.00)
    };

    private TunerLogic() {
    }

    /** 目标音与实际音的偏差(音分)。正数=偏高,负数=偏低。 */
    public static double centsOff(double detected, double target) {
        if (detected <= 0 || target <= 0) {
            return 0;
        }
        return 1200.0 * Math.log(detected / target) / Math.log(2.0);
    }

    /**
     * 匹配结果。
     *
     * @param note      离检测频率最近的弦(永远有值 —— 四弦覆盖整个识别区间)
     * @param cents     相对该弦的偏差,带符号(正=偏高)
     * @param confident 偏差是否在 {@link #MATCH_WINDOW_CENTS} 之内
     *                  (即"这确实像这根弦" vs "不太像小提琴的弦")
     */
    public static final class Match {
        public final Note note;
        public final double cents;
        public final boolean confident;

        Match(Note note, double cents, boolean confident) {
            this.note = note;
            this.cents = cents;
            this.confident = confident;
        }
    }

    /**
     * 找出离检测频率最近的弦,并给出偏差与可信度。
     *
     * 单一来源:自动挡的"自动认弦"和手动挡的"提示换弦"都走这个方法,
     * 不允许各自再写一套最近邻判定。
     */
    public static Match match(double detected) {
        Note best = null;
        double bestAbs = Double.MAX_VALUE;
        double bestCents = 0;
        for (Note note : NOTES) {
            double cents = centsOff(detected, note.freq);
            if (Math.abs(cents) < bestAbs) {
                bestAbs = Math.abs(cents);
                bestCents = cents;
                best = note;
            }
        }
        return new Match(best, bestCents, bestAbs <= MATCH_WINDOW_CENTS);
    }

    /** 判定结果。 */
    public enum Verdict {
        IN_TUNE, LOW, HIGH
    }

    /** 偏差落在容差内即为 IN_TUNE,负数为 LOW,正数为 HIGH。 */
    public static Verdict verdict(double cents) {
        if (Math.abs(cents) <= IN_TUNE_CENTS) {
            return Verdict.IN_TUNE;
        }
        return cents < 0 ? Verdict.LOW : Verdict.HIGH;
    }

    public static String formatHz(double hz) {
        return String.format(java.util.Locale.US, "%.1f", hz);
    }
}
