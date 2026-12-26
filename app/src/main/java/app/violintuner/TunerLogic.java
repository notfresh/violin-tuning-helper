package app.violintuner;

/**
 * 小提琴四根空弦的标准音高(A4 = 440Hz 基准)。
 * 纯数据 + 纯计算,不依赖 Android,便于单测。
 */
public final class TunerLogic {

    /** 判定为"准"的音分容差(±5 音分)。 */
    public static final int IN_TUNE_CENTS = 5;

    /** 超出这个范围就认为不是目标弦,提示换弦。 */
    public static final int SWITCH_SUGGEST_CENTS = 50;

    /** 一根弦。 */
    public static final class Note {
        public final String name;
        public final double freq;

        Note(String name, double freq) {
            this.name = name;
            this.freq = freq;
        }
    }

    /** 从高到低排列:G3 D4 A4 E5。 */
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

    /** 离给定频率最近的弦;都不接近返回 null。 */
    public static Note nearestNote(double detected) {
        Note best = null;
        double bestCents = Double.MAX_VALUE;
        for (Note note : NOTES) {
            double cents = Math.abs(centsOff(detected, note.freq));
            if (cents < bestCents) {
                bestCents = cents;
                best = note;
            }
        }
        return bestCents <= SWITCH_SUGGEST_CENTS ? best : null;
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
