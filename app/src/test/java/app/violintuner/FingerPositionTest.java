package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 把位表(一把位 ~ 四把位)的正确性。
 *
 * 关键约定:同一把位内,四个弦用的是**同一套手指位置**。
 * 1 指落在空弦上方某个音程,其余手指按固定手型依次排列。
 */
public class FingerPositionTest {

    private static final double EPS = 0.01;

    /**
     * 各把位的半音偏移(下标 0=空弦,1~4=各指)。
     *
     * 由"每根空弦是自己那个调的大调第1级 + 1指落在第几级"推导得出。
     * 二把位和四把位曾经是手写错的 —— 现在只作为回归对照,
     * 真正的规则校验见 {@link PositionDerivationTest}。
     */
    private static final int[][] EXPECTED_SHAPES = {
            {0, 2, 4, 5, 7},     // 一把位:1指第2级 -> 2指与3指靠
            {0, 4, 5, 7, 9},     // 二把位:1指第3级 -> 1指与2指靠
            {0, 5, 7, 9, 11},    // 三把位:1指第4级 -> 均匀展开
            {0, 7, 9, 11, 12}    // 四把位:1指第5级 -> 3指与4指靠
    };

    @Test
    public void 四个把位() {
        assertEquals(4, FingerPosition.POSITIONS.length);
        assertEquals("一把位", FingerPosition.POSITIONS[0].name);
        assertEquals("二把位", FingerPosition.POSITIONS[1].name);
        assertEquals("三把位", FingerPosition.POSITIONS[2].name);
        assertEquals("四把位", FingerPosition.POSITIONS[3].name);
    }

    @Test
    public void 每把位四个手型_按弦排序() {
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            assertEquals(pos.name + " 手型数不对",
                    FingerPosition.STRINGS_PER_POSITION, pos.shapes.length);
            assertEquals("G", pos.shapes[0].stringName);
            assertEquals("D", pos.shapes[1].stringName);
            assertEquals("A", pos.shapes[2].stringName);
            assertEquals("E", pos.shapes[3].stringName);
        }
    }

    @Test
    public void 每手型五个音_空弦加四指() {
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            for (FingerPosition.HandShape shape : pos.shapes) {
                assertEquals(pos.name + " " + shape.stringName + " 弦音数不对",
                        FingerPosition.NOTES_PER_SHAPE, shape.notes.length);
                assertEquals("第 0 个应是空弦", 0, shape.notes[0].finger);
                assertEquals("第 4 个应是四指", 4, shape.notes[4].finger);
            }
        }
    }

    @Test
    public void 同把位内四根弦手型完全相同() {
        for (int p = 0; p < FingerPosition.POSITIONS.length; p++) {
            int[] expected = EXPECTED_SHAPES[p];
            for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[p].shapes) {
                for (int i = 0; i < expected.length; i++) {
                    assertEquals(FingerPosition.POSITIONS[p].name + " "
                                    + shape.stringName + " 弦第 " + i + " 个音偏移不对",
                            expected[i], shape.notes[i].semitones);
                }
            }
        }
    }

    @Test
    public void 一把位A弦手型是用户说的那一组() {
        // 用户原话:A弦,最后一个音是四指 = mi = E
        FingerPosition.HandShape a = FingerPosition.POSITIONS[0].shapes[2];
        assertEquals("A4", a.notes[0].name);
        assertEquals("B4", a.notes[1].name);
        assertEquals("C♯5", a.notes[2].name);
        assertEquals("D5", a.notes[3].name);
        assertEquals("E5", a.notes[4].name);
    }

    @Test
    public void 一把位四根弦音名正确() {
        FingerPosition.Position p1 = FingerPosition.POSITIONS[0];
        assertEquals("G3", p1.shapes[0].notes[0].name);
        assertEquals("D4", p1.shapes[0].notes[4].name);
        assertEquals("D4", p1.shapes[1].notes[0].name);
        assertEquals("A4", p1.shapes[1].notes[4].name);
        assertEquals("E5", p1.shapes[3].notes[0].name);
        assertEquals("B5", p1.shapes[3].notes[4].name);
    }

    @Test
    public void 空弦标准频率正确() {
        // 空弦在所有把位都相同 —— 把位不改变空弦
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            assertEquals(196.00, pos.shapes[0].standardOpenFreq(), 0.01);
            assertEquals(293.66, pos.shapes[1].standardOpenFreq(), 0.01);
            assertEquals(440.00, pos.shapes[2].standardOpenFreq(), 0.01);
            assertEquals(659.25, pos.shapes[3].standardOpenFreq(), 0.01);
        }
    }

    @Test
    public void 频率换算正确() {
        assertEquals(440.0, FingerPosition.frequency(440.0, 0), EPS);
        assertEquals(466.16, FingerPosition.frequency(440.0, 1), 0.01);
        assertEquals(880.0, FingerPosition.frequency(440.0, 12), EPS);
        assertEquals(220.0, FingerPosition.frequency(440.0, -12), EPS);
    }

    @Test
    public void 音分换算对称() {
        double up = TunerLogic.centsOff(440.0 * Math.pow(2, 7.0 / 12), 440.0);
        double down = TunerLogic.centsOff(440.0 * Math.pow(2, -7.0 / 12), 440.0);
        assertEquals(700.0, up, 0.1);
        assertEquals(-700.0, down, 0.1);
    }

    @Test
    public void 一把位四指比空弦高五度() {
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            double open = FingerPosition.frequency(440.0, shape.a4Offset);
            double fourth = FingerPosition.frequency(440.0,
                    shape.a4Offset + shape.notes[4].semitones);
            assertEquals(shape.stringName + " 弦四指不是高五度",
                    700.0, TunerLogic.centsOff(fourth, open), 0.1);
        }
    }

    @Test
    public void 音名换算正确() {
        assertEquals("A4", FingerPosition.noteName(69));
        assertEquals("C4", FingerPosition.noteName(60));
        assertEquals("E6", FingerPosition.noteName(88));
        assertEquals("G3", FingerPosition.noteName(55));
        assertEquals("C♯5", FingerPosition.noteName(73));
    }

    @Test
    public void 全部八十个音的最高频率在识别范围内() {
        // 四把位 E 弦四指 = E6 = 1318.5Hz,识别上限必须高于它
        double max = 0;
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            for (FingerPosition.HandShape shape : pos.shapes) {
                for (FingerPosition.Note note : shape.notes) {
                    double hz = FingerPosition.frequency(440.0, shape.a4Offset + note.semitones);
                    if (hz > max) {
                        max = hz;
                    }
                }
            }
        }
        assertEquals("最高音应是 E6 = 1318.5Hz", 1318.51, max, 0.1);
        assertTrue("最高音必须低于 YIN 识别上限 1400Hz", max < 1400.0);
        assertTrue("最高音常量应与实际计算一致",
                Math.abs(max - FingerPosition.HIGHEST_FREQ) < 0.1);
    }

    @Test
    public void 各把位音阶递增_不重复() {
        // 同一根弦上,把位越高音越高
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            for (int p = 1; p < FingerPosition.POSITIONS.length; p++) {
                FingerPosition.HandShape higher = FingerPosition.POSITIONS[p].shapes[2];
                assertTrue("把位升高后 1 指应更高",
                        FingerPosition.POSITIONS[p].shapes[2].notes[1].semitones
                                > FingerPosition.POSITIONS[p - 1].shapes[2].notes[1].semitones);
            }
        }
    }

    // ---- 手型:手指之间的关系(指距) ----

    @Test
    public void 一把位四根弦手型关系完全相同() {
        // 用户原话:"手型就是几个手指头的关系"
        String g = FingerPosition.POSITIONS[0].shapes[0].intervalPattern();
        for (int s = 1; s < FingerPosition.POSITIONS[0].shapes.length; s++) {
            assertEquals("一把位内四根弦的手型关系应相同",
                    g, FingerPosition.POSITIONS[0].shapes[s].intervalPattern());
        }
        // 只算指头之间(1-2指/2-3指/3-4指)
        assertEquals("全音·半音·全音", g);
    }

    @Test
    public void 各把位手型关系正确() {
        assertEquals("全音·半音·全音",
                FingerPosition.POSITIONS[0].intervalPattern());
        assertEquals("半音·全音·全音",
                FingerPosition.POSITIONS[1].intervalPattern());
        assertEquals("全音·全音·全音",
                FingerPosition.POSITIONS[2].intervalPattern());
        assertEquals("全音·全音·半音",
                FingerPosition.POSITIONS[3].intervalPattern());
    }

    @Test
    public void 同一把位所有弦手型关系都一样() {
        // 每个把位内,四根弦的手型(指距)完全相同
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            String first = pos.shapes[0].intervalPattern();
            for (int s = 1; s < pos.shapes.length; s++) {
                assertEquals(pos.name + " 内手型应一致",
                        first, pos.shapes[s].intervalPattern());
            }
        }
    }

    @Test
    public void 升降号各不相同_所以要分开练() {
        // 一把位:G 弦无升降号,D 弦 F♯,A 弦 C♯,E 弦 F♯ G♯
        FingerPosition.Position p1 = FingerPosition.POSITIONS[0];
        assertEquals("无升降号", p1.shapes[0].accidentalSummary());
        assertEquals("F♯", p1.shapes[1].accidentalSummary());
        assertEquals("C♯", p1.shapes[2].accidentalSummary());
        assertEquals("F♯ G♯", p1.shapes[3].accidentalSummary());
    }

    @Test
    public void 含升降号的手型被正确标记() {
        FingerPosition.Position p1 = FingerPosition.POSITIONS[0];
        assertFalse(p1.shapes[0].hasAccidentals());
        assertTrue(p1.shapes[1].hasAccidentals());
        assertTrue(p1.shapes[2].hasAccidentals());
        assertTrue(p1.shapes[3].hasAccidentals());
    }

    @Test
    public void 音程名换算正确() {
        assertEquals("半音", FingerPosition.intervalName(1));
        assertEquals("全音", FingerPosition.intervalName(2));
        assertEquals("小三度", FingerPosition.intervalName(3));
        assertEquals("大三度", FingerPosition.intervalName(4));
        assertEquals("纯四度", FingerPosition.intervalName(5));
        assertEquals("纯五度", FingerPosition.intervalName(7));
        assertEquals("八度", FingerPosition.intervalName(12));
    }

    @Test
    public void 手指标签正确() {
        FingerPosition.HandShape a = FingerPosition.POSITIONS[0].shapes[2];
        assertEquals("空弦", a.fingerLabel(0));
        assertEquals("1指", a.fingerLabel(1));
        assertEquals("4指", a.fingerLabel(4));
    }
}
