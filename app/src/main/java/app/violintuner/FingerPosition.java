package app.violintuner;

/**
 * 小提琴把位表:每个把位有 4 个手型(对应 4 根弦 G/D/A/E),
 * 每个手型 5 个音(空弦 + 4 指)。
 *
 * 关键结构:**同一把位内,四个弦用的是同一套手指位置** ——
 * 1 指落在空弦上方某个音程,其余手指按固定手型依次排列。
 * 这就是"一把位/二把位/三把位/四把位"的教学内容本身。
 *
 * 把位与 1 指位置:
 * <pre>
 *   一把位  1指 = 空弦上方全音   (2 个半音)
 *   二把位  1指 = 空弦上方大三度 (4 个半音)
 *   三把位  1指 = 空弦上方纯四度 (5 个半音)
 *   四把位  1指 = 空弦上方纯五度 (7 个半音)
 * </pre>
 *
 * 音名由半音偏移算出(不手写音名表 —— 手写 80 个必错)。
 * 升号记法为主,只有 B 用降号(小提琴记谱惯例)。
 */
public final class FingerPosition {

    /** 一个手指位置对应的音。 */
    public static final class Note {
        /** 0 = 空弦,1~4 = 第几指。 */
        public final int finger;
        /** 显示名,带升降号和八度,如 "C♯5"。 */
        public final String name;
        /** 相对空弦的半音数。 */
        public final int semitones;

        Note(int finger, String name, int semitones) {
            this.finger = finger;
            this.name = name;
            this.semitones = semitones;
        }
    }

    /** 一个手型 = 一根弦上的 5 个音。 */
    public static final class HandShape {
        /** 弦名:"G" / "D" / "A" / "E"。 */
        public final String stringName;
        /** 空弦相对 A4 的半音数:G3=-14, D4=-7, A4=0, E5=+7。 */
        public final int a4Offset;
        /** 5 个音,notes[0] 是空弦。 */
        public final Note[] notes;

        HandShape(String stringName, int a4Offset, Note[] notes) {
            this.stringName = stringName;
            this.a4Offset = a4Offset;
            this.notes = notes;
        }

        /** A4=440 时的空弦标准频率。 */
        public double standardOpenFreq() {
            return 440.0 * Math.pow(2, a4Offset / 12.0);
        }
    }

    /** 一个把位 = 4 个手型。 */
    public static final class Position {
        /** 把位名:"一把位" 等。 */
        public final String name;
        /** 4 个手型,按 G/D/A/E 顺序。 */
        public final HandShape[] shapes;

        Position(String name, HandShape[] shapes) {
            this.name = name;
            this.shapes = shapes;
        }
    }

    /** A4 的 MIDI 编号(60 = C4, 69 = A4)。 */
    private static final int MIDI_A4 = 69;

    /**
     * 音名表:一律用升号记法(小提琴记谱惯例)。
     */
    private static final String[] NOTE_NAMES = {
            "C", "C♯", "D", "D♯", "E", "F",
            "F♯", "G", "G♯", "A", "A♯", "B"
    };

    /** 四根弦空弦相对 A4 的半音数(小提琴从低到高 G3 D4 A4 E5)。 */
    private static final int[] STRING_OFFSETS = {-14, -7, 0, 7};
    private static final String[] STRING_NAMES = {"G", "D", "A", "E"};

    /**
     * 每个把位内,5 个音相对空弦的半音偏移。
     * 下标 0=空弦,1~4=各指。
     */
    private static final int[][] POSITION_SHAPES = {
            {0, 2, 4, 5, 7},     // 一把位:全音,大三度,纯四度,纯五度
            {0, 4, 6, 7, 9},     // 二把位:大三度,纯四度,纯五度,大六度
            {0, 5, 7, 9, 11},    // 三把位:纯四度,纯五度,大六度,大七度
            {0, 7, 9, 10, 12}    // 四把位:纯五度,大六度,小七度,八度
    };

    private static final String[] POSITION_NAMES = {"一把位", "二把位", "三把位", "四把位"};

    /** 全部把位(4 个)。必须在 NOTE_NAMES 等常量之后初始化。 */
    public static final Position[] POSITIONS = buildPositions();

    private FingerPosition() {
    }

    private static Position[] buildPositions() {
        Position[] result = new Position[POSITION_SHAPES.length];
        for (int p = 0; p < POSITION_SHAPES.length; p++) {
            int[] offsets = POSITION_SHAPES[p];
            HandShape[] shapes = new HandShape[STRING_NAMES.length];
            for (int s = 0; s < STRING_NAMES.length; s++) {
                int open = STRING_OFFSETS[s];
                Note[] notes = new Note[offsets.length];
                for (int n = 0; n < offsets.length; n++) {
                    int midi = MIDI_A4 + open + offsets[n];
                    notes[n] = new Note(n, noteName(midi), offsets[n]);
                }
                shapes[s] = new HandShape(STRING_NAMES[s], open, notes);
            }
            result[p] = new Position(POSITION_NAMES[p], shapes);
        }
        return result;
    }

    /** MIDI 编号转音名,如 69 -> "A4"。 */
    public static String noteName(int midi) {
        int pitch = midi % 12;
        int octave = midi / 12 - 1;
        return NOTE_NAMES[pitch] + octave;
    }

    /** 相对某基准频率,某半音偏移对应的频率。 */
    public static double frequency(double baseFreq, int semitones) {
        return baseFreq * Math.pow(2, semitones / 12.0);
    }

    /** 每个手型的音数(空弦 + 4 指)。 */
    public static final int NOTES_PER_SHAPE = 5;

    /** 每个把位的手型数(G/D/A/E)。 */
    public static final int STRINGS_PER_POSITION = 4;

    /** 全部 80 个音里的最高频率(A4=440 基准下的四把位 E 弦四指 E6)。 */
    public static final double HIGHEST_FREQ = 440.0 * Math.pow(2, 19.0 / 12.0);
}
