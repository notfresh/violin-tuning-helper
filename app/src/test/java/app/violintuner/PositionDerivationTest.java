package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
 *
 * <p>当前产品只开放一把位(初学者阶段),所以这里只校验一把位;
 * 但校验走的是规则,以后加把位时把级数加进断言即可。
 */
public class PositionDerivationTest {

    /** 大调音阶各级相对第 1 级的半音数。 */
    private static final int[] MAJOR_SCALE = {0, 2, 4, 5, 7, 9, 11, 12};

    /** 各弦空弦 MIDI(G3 D4 A4 E5)。 */
    private static final int[] STRING_MIDI = {55, 62, 69, 76};

    @Test
    public void 开放一把位和三把位() {
        assertEquals("目前开放一把位和三把位", 2, FingerPosition.POSITIONS.length);
        assertEquals("一把位", FingerPosition.POSITIONS[0].name);
        assertEquals("三把位", FingerPosition.POSITIONS[1].name);
    }

    @Test
    public void 各把位的音完全符合音阶推导规则() {
        // 一把位:1 指第 2 级;三把位:1 指第 4 级
        int[] firstDegrees = {2, 4};
        for (int p = 0; p < FingerPosition.POSITIONS.length; p++) {
            int d1 = firstDegrees[p];
            FingerPosition.Position pos = FingerPosition.POSITIONS[p];
            for (int s = 0; s < STRING_MIDI.length; s++) {
                FingerPosition.HandShape shape = pos.shapes[s];
                int tonic = STRING_MIDI[s];
                for (int n = 0; n < 5; n++) {
                    int degree = (n == 0) ? 1 : (d1 + n - 1);
                    int expectedMidi = tonic + MAJOR_SCALE[degree - 1];
                    assertEquals(pos.name + " " + shape.stringName + " 第 " + n + " 个音",
                            expectedMidi, tonic + shape.notes[n].semitones);
                    assertEquals("音名也对不上",
                            FingerPosition.noteName(expectedMidi), shape.notes[n].name);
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
    public void 一把位是2指与3指靠() {
        // 用户原话:"一手型是,23指靠拢,在每个弦都是一样的"
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            assertEquals(shape.stringName + " 弦应该是 2指与3指靠",
                    "2指与3指靠", shape.closeFingers());
            assertEquals(shape.stringName + " 弦靠近的指头索引应为 2",
                    2, shape.closeFingerIndex());
        }
    }

    @Test
    public void 一把位手指关系是全音半音全音() {
        // 只算指头之间(1-2指/2-3指/3-4指)
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            assertEquals(shape.stringName + " 弦指距",
                    "全音·半音·全音", shape.intervalPattern());
        }
    }

    @Test
    public void 一把位整体就是A大调音阶() {
        // 用户原话:"那个音准练习,其实是个一把位A大调,是不是?"
        //
        // 乐理上成立:一把位的 20 个音按音高排开,全部落在 A 大调音阶上 ——
        // 从低音 G3 到高音 B5,一个音都不例外。
        //
        // A 大调音阶相对 A4 的半音偏移(往下也要):
        //   A3=-12 B3=-10 C♯4=-9 D4=-7 E4=-5 F♯4=-3 G♯4=-2
        //   A4=0  B4=2   C♯5=4  D5=5  E5=7  F♯5=9  G♯5=11
        //   A5=12 B5=14 ...
        int[] aMajor = {-14, -12, -10, -9, -7, -5, -3, -2,
                        0, 2, 4, 5, 7, 9, 11, 12, 14};

        java.util.TreeSet<Integer> all = new java.util.TreeSet<>();
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            for (FingerPosition.Note note : shape.notes) {
                all.add(shape.a4Offset + note.semitones);
            }
        }
        assertEquals("一把位不同音高的数量不对", aMajor.length, all.size());
        int i = 0;
        for (int semi : all) {
            assertEquals("第 " + (i + 1) + " 个音高偏移不对(应落在 A 大调音阶上)",
                    aMajor[i], semi);
            i++;
        }
    }

    @Test
    public void 每根弦的一把位五音都是它自己调的1到5级() {
        // G弦→G大调, D弦→D大调, A弦→A大调, E弦→E大调
        String[] expectNames = {
                "G3 A3 B3 C4 D4",        // G 大调
                "D4 E4 F♯4 G4 A4",       // D 大调
                "A4 B4 C♯5 D5 E5",       // A 大调
                "E5 F♯5 G♯5 A5 B5",      // E 大调
        };
        int[] expectTonic = {55, 62, 69, 76};   // 各调主音 MIDI
        for (int s = 0; s < 4; s++) {
            FingerPosition.HandShape shape = FingerPosition.POSITIONS[0].shapes[s];
            StringBuilder sb = new StringBuilder();
            for (FingerPosition.Note note : shape.notes) {
                if (sb.length() > 0) {
                    sb.append(' ');
                }
                sb.append(note.name);
            }
            assertEquals("第 " + s + " 弦的一把位五音不对",
                    expectNames[s], sb.toString());
            // 主音 = 该弦空弦,五音应依次是主音的大调音阶 1~5 级
            for (int n = 0; n < 5; n++) {
                int expectedMidi = expectTonic[s] + MAJOR_SCALE[n];
                assertEquals("第 " + s + " 弦第 " + n + " 音的 MIDI 不对",
                        expectedMidi, expectTonic[s] + shape.notes[n].semitones);
            }
        }
    }

    @Test
    public void 四根弦手型关系完全相同() {
        String first = FingerPosition.POSITIONS[0].intervalPattern();
        String close = FingerPosition.POSITIONS[0].closeFingers();
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            assertEquals("手型关系应相同", first, shape.intervalPattern());
            assertEquals("靠近的指头应相同", close, shape.closeFingers());
        }
    }

    @Test
    public void 四根弦的差异只在升降号() {
        FingerPosition.Position p1 = FingerPosition.POSITIONS[0];
        assertEquals("无升降号", p1.shapes[0].accidentalSummary());
        assertEquals("F♯", p1.shapes[1].accidentalSummary());
        assertEquals("C♯", p1.shapes[2].accidentalSummary());
        assertEquals("F♯ G♯", p1.shapes[3].accidentalSummary());

        assertFalse(p1.shapes[0].hasAccidentals());
        assertTrue(p1.shapes[1].hasAccidentals());
        assertTrue(p1.shapes[2].hasAccidentals());
        assertTrue(p1.shapes[3].hasAccidentals());
    }

    @Test
    public void 一把位A弦是用户说的那一组() {
        // 用户原话:A弦,最后一个音是四指 = mi = E
        FingerPosition.HandShape a = FingerPosition.POSITIONS[0].shapes[2];
        assertEquals("A4", a.notes[0].name);
        assertEquals("B4", a.notes[1].name);
        assertEquals("C♯5", a.notes[2].name);
        assertEquals("D5", a.notes[3].name);
        assertEquals("E5", a.notes[4].name);
    }

    @Test
    public void 二十个音的最高频率在识别范围内() {
        double max = 0;
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            for (FingerPosition.Note note : shape.notes) {
                double hz = FingerPosition.frequency(440.0,
                        shape.a4Offset + note.semitones);
                if (hz > max) {
                    max = hz;
                }
            }
        }
        // 一把位最高音 = E 弦四指 B5 = 987.8Hz
        assertEquals("最高音应是 B5 = 987.8Hz", 987.77, max, 0.1);
        assertTrue("最高音 " + max + "Hz 必须在 YIN 上限 1400Hz 之下", max < 1400.0);
    }

    @Test
    public void 半音只出现在2指与3指之间() {
        // 一把位的 5 个音里,只有 2指->3指 之间是半音
        FingerPosition.HandShape a = FingerPosition.POSITIONS[0].shapes[2];
        assertEquals(2, a.notes[1].semitones - a.notes[0].semitones);   // 空弦->1指 全音
        assertEquals(2, a.notes[2].semitones - a.notes[1].semitones);   // 1指->2指 全音
        assertEquals(1, a.notes[3].semitones - a.notes[2].semitones);   // 2指->3指 半音
        assertEquals(2, a.notes[4].semitones - a.notes[3].semitones);   // 3指->4指 全音
    }
}
