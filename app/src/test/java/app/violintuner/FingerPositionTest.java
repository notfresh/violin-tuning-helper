package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 一把位手型表的正确性。
 *
 * 关键约定:四个手型的**手型相同** —— 1 指落在空弦上方全音,
 * 之后 +2 / +4 / +5 / +7 个半音。这是初学者最先练的固定手型。
 */
public class FingerPositionTest {

    private static final double EPS = 0.01;

    @Test
    public void 四个手型() {
        assertEquals(4, FingerPosition.FIRST_POSITION.length);
        assertEquals("G", FingerPosition.FIRST_POSITION[0].stringName);
        assertEquals("D", FingerPosition.FIRST_POSITION[1].stringName);
        assertEquals("A", FingerPosition.FIRST_POSITION[2].stringName);
        assertEquals("E", FingerPosition.FIRST_POSITION[3].stringName);
    }

    @Test
    public void 每手型五个音_空弦加四指() {
        for (FingerPosition.HandShape shape : FingerPosition.FIRST_POSITION) {
            assertEquals(shape.stringName + " 弦音数不对",
                    FingerPosition.NOTES_PER_SHAPE, shape.notes.length);
            assertEquals("第 0 个应是空弦", 0, shape.notes[0].finger);
            assertEquals("第 4 个应是四指", 4, shape.notes[4].finger);
        }
    }

    @Test
    public void 四根弦手型完全相同() {
        // 每个手型的半音偏移序列必须一致 —— 这是"同一套手型"的定义
        int[] expected = {0, 2, 4, 5, 7};
        for (FingerPosition.HandShape shape : FingerPosition.FIRST_POSITION) {
            for (int i = 0; i < expected.length; i++) {
                assertEquals(shape.stringName + " 弦第 " + i + " 个音偏移不对",
                        expected[i], shape.notes[i].semitones);
            }
        }
    }

    @Test
    public void A弦手型是用户说的那一组() {
        // 用户原话:A弦,最后一个音是四指 = mi = E
        FingerPosition.HandShape a = FingerPosition.FIRST_POSITION[2];
        assertEquals("A4", a.notes[0].name);
        assertEquals("B4", a.notes[1].name);
        assertEquals("C♯5", a.notes[2].name);
        assertEquals("D5", a.notes[3].name);
        assertEquals("E5", a.notes[4].name);
    }

    @Test
    public void 四根弦的音名正确() {
        assertEquals("G3", FingerPosition.FIRST_POSITION[0].notes[0].name);
        assertEquals("D4", FingerPosition.FIRST_POSITION[0].notes[4].name);
        assertEquals("D4", FingerPosition.FIRST_POSITION[1].notes[0].name);
        assertEquals("A4", FingerPosition.FIRST_POSITION[1].notes[4].name);
        assertEquals("E5", FingerPosition.FIRST_POSITION[3].notes[0].name);
        assertEquals("B5", FingerPosition.FIRST_POSITION[3].notes[4].name);
    }

    @Test
    public void 空弦标准频率正确() {
        // A4=440 基准下的四根空弦
        assertEquals(196.00, FingerPosition.FIRST_POSITION[0].standardOpenFreq(), 0.01);
        assertEquals(293.66, FingerPosition.FIRST_POSITION[1].standardOpenFreq(), 0.01);
        assertEquals(440.00, FingerPosition.FIRST_POSITION[2].standardOpenFreq(), 0.01);
        assertEquals(659.25, FingerPosition.FIRST_POSITION[3].standardOpenFreq(), 0.01);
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
        // +7 半音和 -7 半音应互为相反数
        double up = TunerLogic.centsOff(440.0 * Math.pow(2, 7.0 / 12), 440.0);
        double down = TunerLogic.centsOff(440.0 * Math.pow(2, -7.0 / 12), 440.0);
        assertEquals(700.0, up, 0.1);
        assertEquals(-700.0, down, 0.1);
    }

    @Test
    public void 四指音比空弦高七度() {
        for (FingerPosition.HandShape shape : FingerPosition.FIRST_POSITION) {
            double open = FingerPosition.frequency(440.0, shape.a4Offset);
            double fourth = FingerPosition.frequency(440.0,
                    shape.a4Offset + shape.notes[4].semitones);
            assertEquals(shape.stringName + " 弦四指不是高五度",
                    700.0, TunerLogic.centsOff(fourth, open), 0.1);
        }
    }
}
