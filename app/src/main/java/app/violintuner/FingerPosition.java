package app.violintuner;

/**
 * 小提琴一把位的「手型」表:每根弦上空弦 + 4 个手指位置 = 5 个音。
 *
 * 关键约定:**四个手型的手型是一样的** —— 1 指落在空弦上方全音(2 个半音),
 * 之后依次是 +2 / +4 / +5 / +7 个半音。
 * 这是初学者最先练的固定手型,也是小提琴标准一把位的基本形状:
 *
 * <pre>
 *   G弦: G3  A3   B3   C4   D4      (1指 +2, 2指 +4, 3指 +5, 4指 +7)
 *   D弦: D4  E4   F4   G4   A4
 *   A弦: A4  B4   C♯5  D5   E5
 *   E弦: E5  F♯5  G♯5  A5   B5
 * </pre>
 *
 * 纯数据 + 纯计算,不依赖 Android,便于单测。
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

    /** 一把位的四个手型(按弦从低到高)。 */
    public static final HandShape[] FIRST_POSITION = {
            new HandShape("G", -14, new Note[]{
                    new Note(0, "G3", 0),
                    new Note(1, "A3", 2),
                    new Note(2, "B3", 4),
                    new Note(3, "C4", 5),
                    new Note(4, "D4", 7)
            }),
            new HandShape("D", -7, new Note[]{
                    new Note(0, "D4", 0),
                    new Note(1, "E4", 2),
                    new Note(2, "F4", 4),
                    new Note(3, "G4", 5),
                    new Note(4, "A4", 7)
            }),
            new HandShape("A", 0, new Note[]{
                    new Note(0, "A4", 0),
                    new Note(1, "B4", 2),
                    new Note(2, "C♯5", 4),
                    new Note(3, "D5", 5),
                    new Note(4, "E5", 7)
            }),
            new HandShape("E", 7, new Note[]{
                    new Note(0, "E5", 0),
                    new Note(1, "F♯5", 2),
                    new Note(2, "G♯5", 4),
                    new Note(3, "A5", 5),
                    new Note(4, "B5", 7)
            })
    };

    private FingerPosition() {
    }

    /** 相对某基准频率,某半音偏移对应的频率。 */
    public static double frequency(double baseFreq, int semitones) {
        return baseFreq * Math.pow(2, semitones / 12.0);
    }

    /** 每个手型的音数(空弦 + 4 指)。 */
    public static final int NOTES_PER_SHAPE = 5;
}
