package app.violintuner;

/**
 * 小提琴把位表:每个把位有 4 个手型(对应 4 根弦 G/D/A/E),
 * 每个手型 5 个音(空弦 + 4 指)。
 *
 * <h3>数据是推导出来的,不是手写的</h3>
 *
 * 唯一规则:
 * <ol>
 *   <li>每根空弦是它自己那个调的大调音阶第 1 级
 *       (G 弦 = G 大调,D 弦 = D 大调,A 弦 = A 大调,E 弦 = E 大调)</li>
 *   <li>把位 = 1 指落在第几级:
 *       1把位=第2级,2把位=第3级,3把位=第4级,4把位=第5级</li>
 *   <li>4 个手指依次落在第 d1, d1+1, d1+2, d1+3 级</li>
 * </ol>
 *
 * 大调音阶各级相对第 1 级的半音数:0, 2, 4, 5, 7, 9, 11, 12
 * —— 其中只有 3 级和 4 级之间是半音(5-4=1),这就是"哪个指头靠"的来源。
 *
 * <h3>手型的本质</h3>
 *
 * 手型 = <b>手指之间的关系(指距)</b>。同一把位里四根弦的指距完全相同,
 * 差异全在落在不同弦上时的<b>升降号</b>。
 *
 * 哪个指头靠,取决于音阶里唯一的半音落在哪两级之间:
 * <pre>
 *   1把位 1指在第2级 -> 半音在第3、4级 -> 2指与3指靠
 *   2把位 1指在第3级 -> 半音在第3、4级 -> 1指与2指靠
 *   3把位 1指在第4级 -> 全是全音       -> 均匀展开,无靠近
 *   4把位 1指在第5级 -> 半音在第7、8级 -> 3指与4指靠
 * </pre>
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

        /**
         * 手指之间的间隔(1-2指 / 2-3指 / 3-4指),如 "全音·半音·全音"。
         *
         * 这是"手型"的本质 —— 和哪根弦无关,和音名也无关。
         * 不含"空弦→1指"那一段,那不是指头之间的关系。
         */
        public String intervalPattern() {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i < notes.length - 1; i++) {
                if (sb.length() > 0) {
                    sb.append('·');
                }
                sb.append(intervalName(notes[i + 1].semitones - notes[i].semitones));
            }
            return sb.toString();
        }

        /**
         * 哪个指头靠在一起(半音的那一对)。
         *
         * 返回如 "2指与3指靠";三把位这种全是全音的返回 "四指均匀展开"。
         */
        public String closeFingers() {
            for (int i = 1; i < notes.length - 1; i++) {
                if (notes[i + 1].semitones - notes[i].semitones == 1) {
                    return i + "指与" + (i + 1) + "指靠";
                }
            }
            return "四指均匀展开";
        }

        /** 靠近的那对指头里靠前的那个(1~4);没有则返回 -1。 */
        public int closeFingerIndex() {
            for (int i = 1; i < notes.length - 1; i++) {
                if (notes[i + 1].semitones - notes[i].semitones == 1) {
                    return i;
                }
            }
            return -1;
        }

        /** 手指标签:空弦 / 1指 / 2指 / 3指 / 4指。 */
        public String fingerLabel(int noteIndex) {
            return noteIndex == 0 ? "空弦" : (noteIndex + "指");
        }

        /**
         * 5 个音的音名(不带八度),如 "G A B C D"。
         *
         * 用来看**手型的实际样子** —— 升降号直接写在音名上,
         * 一眼就能看出这个手型在哪个音上要抬指。
         */
        public String noteNamesShort() {
            StringBuilder sb = new StringBuilder();
            for (Note note : notes) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                // 去掉八度数字,只留音名
                sb.append(note.name.replaceAll("[0-9]", ""));
            }
            return sb.toString();
        }

        /**
         * 这个手型里带升号/降号的音。
         *
         * 这正是四根弦手型之所以**看起来一样但实际不同**的原因:
         * 手指关系完全一致,但落在不同弦上,有的音需要升号,
         * 手就要多伸一点 —— 所以要分开练。
         *
         * 例:一把位 G 弦无升降号,D 弦 F♯,A 弦 C♯,E 弦 F♯ G♯。
         */
        public String accidentalSummary() {
            StringBuilder sb = new StringBuilder();
            for (Note note : notes) {
                if (note.name.indexOf('♯') < 0 && note.name.indexOf('♭') < 0) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                // 只取音名部分(去掉八度数字)
                sb.append(note.name.replaceAll("[0-9]", ""));
            }
            return sb.length() == 0 ? "无升降号" : sb.toString();
        }

        /** 这个手型是否含升降号。 */
        public boolean hasAccidentals() {
            return !"无升降号".equals(accidentalSummary());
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

        /** 这个把位的手指关系(四根弦相同)。 */
        public String intervalPattern() {
            return shapes[0].intervalPattern();
        }

        /** 这个把位哪个指头靠(四根弦相同)。 */
        public String closeFingers() {
            return shapes[0].closeFingers();
        }
    }

    /** A4 的 MIDI 编号(60 = C4, 69 = A4)。 */
    private static final int MIDI_A4 = 69;

    /**
     * 大调音阶各级相对第 1 级的半音数(第 1~8 级)。
     *
     * 注意 5-4=1 —— 全音阶里唯一的半音,在第 3、4 级之间。
     * "哪个指头靠"就是由它决定的。
     */
    private static final int[] MAJOR_SCALE = {0, 2, 4, 5, 7, 9, 11, 12};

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
     * 每个把位,1 指落在第几级(级数从 1 开始)。
     * 1把位=第2级,2把位=第3级,3把位=第4级,4把位=第5级。
     *
     * 手型由这个推导出来,不手写指距表 —— 手写必错(之前就错过两把位)。
     *
     * <p>目前开放一把位和三把位。二把位、四把位暂不开放 ——
     * 要加,往这个数组里加级数即可,其余全部自动推导。
     */
    private static final int[] POSITION_FIRST_DEGREE = {2, 4};

    /** 把位名,下标 = 1指级数 - 2(第2级=一把位,第3级=二把位,…)。 */
    private static final String[] POSITION_NAMES = {"一把位", "二把位", "三把位", "四把位"};

    /** 全部把位(4 个)。必须在 NOTE_NAMES 等常量之后初始化。 */
    public static final Position[] POSITIONS = buildPositions();

    private FingerPosition() {
    }

    private static Position[] buildPositions() {
        Position[] result = new Position[POSITION_FIRST_DEGREE.length];
        for (int p = 0; p < POSITION_FIRST_DEGREE.length; p++) {
            int d1 = POSITION_FIRST_DEGREE[p];
            HandShape[] shapes = new HandShape[STRING_NAMES.length];
            for (int s = 0; s < STRING_NAMES.length; s++) {
                int open = STRING_OFFSETS[s];
                int tonic = MIDI_A4 + open;          // 空弦 = 本调第 1 级
                Note[] notes = new Note[5];
                for (int n = 0; n < 5; n++) {
                    // n=0 是空弦(第1级);n>=1 依次落在第 d1+n-1 级
                    int degree = (n == 0) ? 1 : (d1 + n - 1);
                    int midi = tonic + MAJOR_SCALE[degree - 1];
                    notes[n] = new Note(n, noteName(midi), midi - tonic);
                }
                shapes[s] = new HandShape(STRING_NAMES[s], open, notes);
            }
            // 把位名跟着级数走,避免两个数组长度对不上
            result[p] = new Position(POSITION_NAMES[d1 - 2], shapes);
        }
        return result;
    }

    /** MIDI 编号转音名,如 69 -> "A4"。 */
    public static String noteName(int midi) {
        int pitch = midi % 12;
        int octave = midi / 12 - 1;
        return NOTE_NAMES[pitch] + octave;
    }

    /** 半音数转中文音程名。 */
    public static String intervalName(int semitones) {
        switch (semitones) {
            case 1: return "半音";
            case 2: return "全音";
            case 3: return "小三度";
            case 4: return "大三度";
            case 5: return "纯四度";
            case 6: return "三全音";
            case 7: return "纯五度";
            case 8: return "小六度";
            case 9: return "大六度";
            case 10: return "小七度";
            case 11: return "大七度";
            case 12: return "八度";
            default: return semitones + "半音";
        }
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
