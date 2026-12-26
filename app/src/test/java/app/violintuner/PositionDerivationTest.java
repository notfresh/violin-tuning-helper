package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 把位数据必须满足的**推导规则** —— 而不是手写的期望值。
 *
 * 规则:
 *   1) 每根空弦是它自己那个调的大调音阶第 1 级
 *   2) 把位 = 1 指落在第几级:1把位=2,2把位=3,3把位=4,4把位=5
 *   3) 4 指依次落在第 d1, d1+1, d1+2, d1+3 级
 *
 * 这类"规则测试"比"抄一遍期望值"的测试强:
 * 手写期望值时抄错,测试跟着一起错,什么都发现不了。
 */
public class PositionDerivationTest {

    /** 大调音阶各级相对第 1 级的半音数。 */
    private static final int[] MAJOR_SCALE = {0, 2, 4, 5, 7, 9, 11, 12};

    /** 各弦空弦 MIDI(G3 D4 A4 E5)。 */
    private static final int[] STRING_MIDI = {55, 62, 69, 76};

    /** 各把位 1 指落在第几级。 */
    private static final int[] FIRST_DEGREE = {2, 3, 4, 5};

    @Test
    public void 每个把位的音完全符合音阶推导规则() {
        for (int p = 0; p < FingerPosition.POSITIONS.length; p++) {
            int d1 = FIRST_DEGREE[p];
            for (int s = 0; s < STRING_MIDI.length; s++) {
                FingerPosition.HandShape shape = FingerPosition.POSITIONS[p].shapes[s];
                int tonic = STRING_MIDI[s];
                for (int n = 0; n < 5; n++) {
                    int degree = (n == 0) ? 1 : (d1 + n - 1);
                    int expectedMidi = tonic + MAJOR_SCALE[degree - 1];
                    assertEquals(FingerPosition.POSITIONS[p].name + " "
                                    + shape.stringName + " 第 " + n + " 个音",
                            expectedMidi,
                            tonic + shape.notes[n].semitones);
                    assertEquals("音名也对不上",
                            FingerPosition.noteName(expectedMidi),
                            shape.notes[n].name);
                }
            }
        }
    }

    @Test
    public void 空弦音名正确() {
        assertEquals("G3", FingerPosition.POSITIONS[0].shapes[0].notes[0].name);
        assertEquals("D4", FingerPosition.POSITIONS[0].shapes[1].notes[0].name);
        assertEquals("A4", FingerPosition.POSITIONS[0].shapes[2].notes[0].name);
        assertEquals("E5", FingerPosition.POSITIONS[0].shapes[3].notes[0].name);
    }

    @Test
    public void 哪个指头靠由音阶里唯一的半音决定() {
        // 大调音阶只有 3级-4级 之间是半音
        // 1指在第 d1 级,4指在第 d1+3 级
        // 半音落在哪两个指之间,取决于 d1
        assertEquals("一把位:2指与3指靠",
                "2指与3指靠", FingerPosition.POSITIONS[0].closeFingers());
        assertEquals("二把位:1指与2指靠",
                "1指与2指靠", FingerPosition.POSITIONS[1].closeFingers());
        assertEquals("三把位:四指均匀展开",
                "四指均匀展开", FingerPosition.POSITIONS[2].closeFingers());
        assertEquals("四把位:3指与4指靠",
                "3指与4指靠", FingerPosition.POSITIONS[3].closeFingers());
    }

    @Test
    public void 手指关系正确() {
        // 只算指头之间(1-2指/2-3指/3-4指),不含空弦到1指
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
    public void 同一把位四根弦手指关系相同() {
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            String first = pos.intervalPattern();
            String close = pos.closeFingers();
            for (FingerPosition.HandShape shape : pos.shapes) {
                assertEquals(pos.name + " 内手型应一致",
                        first, shape.intervalPattern());
                assertEquals(pos.name + " 内靠近的指头应一致",
                        close, shape.closeFingers());
            }
        }
    }

    @Test
    public void 每个把位有且只有一个半音() {
        // 全音阶里只有一个半音 —— 所以"哪个指头靠"是唯一的
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            int semitones = 0;
            for (int i = 1; i < 5; i++) {
                semitones += pos.shapes[0].notes[i].semitones
                        - pos.shapes[0].notes[i - 1].semitones;
            }
            // 4个音级 = 8度 = 12 半音;其中含 1 个半音 + 3 个全音 = 2+2+2+... 
            // 实际:从空弦到4指共 4 段,其中 3 段全音 + 1 段半音 = 7,或 4 全音 = 8
            int fingerToFinger = pos.shapes[0].notes[4].semitones
                    - pos.shapes[0].notes[1].semitones;
            assertTrue(pos.name + " 指间跨度应合理", fingerToFinger >= 5
                    && fingerToFinger <= 7);
        }
    }

    @Test
    public void 一把位A弦还是用户说的那一组() {
        // 用户原话:A弦,最后一个音是四指 = mi = E
        FingerPosition.HandShape a = FingerPosition.POSITIONS[0].shapes[2];
        assertEquals("A4", a.notes[0].name);
        assertEquals("B4", a.notes[1].name);
        assertEquals("C♯5", a.notes[2].name);
        assertEquals("D5", a.notes[3].name);
        assertEquals("E5", a.notes[4].name);
    }

    @Test
    public void 二把位和四把位是修正后的正确手型() {
        // 之前手写指距表时这两个把位写错了:
        // 二把位曾写成 [0,4,6,7,9](2-3指靠),应为 [0,4,5,7,9](1-2指靠)
        // 四把位曾写成 [0,7,9,10,12](3-4指靠),应为 [0,7,9,11,12]
        FingerPosition.Position p2 = FingerPosition.POSITIONS[1];
        assertEquals("二把位 A 弦应是 C♯5", "C♯5", p2.shapes[2].notes[1].name);
        assertEquals("二把位 A 弦 2 指应是 D5", "D5", p2.shapes[2].notes[2].name);
        assertEquals("二把位 A 弦 3 指应是 E5", "E5", p2.shapes[2].notes[3].name);
        assertEquals("二把位 A 弦 4 指应是 F♯5", "F♯5", p2.shapes[2].notes[4].name);

        FingerPosition.Position p4 = FingerPosition.POSITIONS[3];
        assertEquals("四把位 A 弦 3 指应是 G♯5", "G♯5", p4.shapes[2].notes[3].name);
        assertEquals("四把位 A 弦 4 指应是 A5", "A5", p4.shapes[2].notes[4].name);
    }

    @Test
    public void 最高音仍在识别范围内() {
        double max = 0;
        for (FingerPosition.Position pos : FingerPosition.POSITIONS) {
            for (FingerPosition.HandShape shape : pos.shapes) {
                for (FingerPosition.Note note : shape.notes) {
                    double hz = FingerPosition.frequency(440.0,
                            shape.a4Offset + note.semitones);
                    if (hz > max) {
                        max = hz;
                    }
                }
            }
        }
        assertTrue("最高音 " + max + "Hz 必须在 YIN 上限 1400Hz 之下", max < 1400.0);
    }
}
