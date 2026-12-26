package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 判断逻辑单测:音分换算 / 准不准判定 / 自动认弦。
 */
public class TunerLogicTest {

    private static final double EPS = 0.5;

    @Test
    public void 标准频率偏差为零() {
        assertEquals(0.0, TunerLogic.centsOff(440.0, 440.0), EPS);
    }

    @Test
    public void 偏高一个半音约等于一百音分() {
        double cents = TunerLogic.centsOff(440.0 * Math.pow(2, 1.0 / 12), 440.0);
        assertEquals(100.0, cents, 1.0);
    }

    @Test
    public void 四根弦标准频率正确() {
        assertEquals("E", TunerLogic.NOTES[0].name);
        assertEquals(659.25, TunerLogic.NOTES[0].freq, 0.01);
        assertEquals(440.00, TunerLogic.NOTES[1].freq, 0.01);
        assertEquals(293.66, TunerLogic.NOTES[2].freq, 0.01);
        assertEquals(196.00, TunerLogic.NOTES[3].freq, 0.01);
    }

    @Test
    public void 容差内判定为已调准() {
        assertEquals(TunerLogic.Verdict.IN_TUNE, TunerLogic.verdict(0));
        assertEquals(TunerLogic.Verdict.IN_TUNE, TunerLogic.verdict(4.9));
        assertEquals(TunerLogic.Verdict.IN_TUNE, TunerLogic.verdict(-4.9));
    }

    @Test
    public void 超出容差判定为偏高或偏低() {
        assertEquals(TunerLogic.Verdict.HIGH, TunerLogic.verdict(6));
        assertEquals(TunerLogic.Verdict.LOW, TunerLogic.verdict(-6));
        assertEquals(TunerLogic.Verdict.HIGH, TunerLogic.verdict(30));
        assertEquals(TunerLogic.Verdict.LOW, TunerLogic.verdict(-30));
    }

    // ---- 自动认弦 ----

    @Test
    public void 认出四根弦各自的标准音高() {
        assertEquals("E", TunerLogic.match(659.25).note.name);
        assertEquals("A", TunerLogic.match(440.0).note.name);
        assertEquals("D", TunerLogic.match(293.66).note.name);
        assertEquals("G", TunerLogic.match(196.0).note.name);
    }

    @Test
    public void 稍微跑调仍然认得出是哪根弦() {
        TunerLogic.Match m = TunerLogic.match(444.0);
        assertEquals("A", m.note.name);
        assertTrue("44Hz 偏差应小于 60 音分", m.confident);
    }

    @Test
    public void 认弦时偏差符号正确() {
        // 比 A 弦标准高 30 音分
        double sharp = 440.0 * Math.pow(2, 30.0 / 1200);
        TunerLogic.Match m = TunerLogic.match(sharp);
        assertEquals("A", m.note.name);
        assertEquals(30.0, m.cents, 1.0);
        assertTrue(m.confident);
    }

    @Test
    public void 偏离四根弦很远时不认为是小提琴弦() {
        // 1000Hz(高到不像小提琴) / 100Hz(低到不像)
        assertFalse(TunerLogic.match(1000.0).confident);
        assertFalse(TunerLogic.match(100.0).confident);
    }

    @Test
    public void 认弦不会串到隔壁弦去() {
        // 关键回归:四弦间隔 700 音分,偏 -349..+349 音分范围内
        // 最近邻必须始终是它自己,不能被认成别的弦。
        for (TunerLogic.Note note : TunerLogic.NOTES) {
            for (int off = -349; off <= 349; off += 7) {
                double f = note.freq * Math.pow(2, off / 1200.0);
                TunerLogic.Match m = TunerLogic.match(f);
                assertEquals(note.name + " 偏 " + off + " 音分被认成了 " + m.note.name,
                        note.name, m.note.name);
            }
        }
    }

    @Test
    public void 认弦的合理范围就是六十音分() {
        double justInside = 440.0 * Math.pow(2, 59.0 / 1200);
        double justOutside = 440.0 * Math.pow(2, 61.0 / 1200);
        assertTrue(TunerLogic.match(justInside).confident);
        assertFalse(TunerLogic.match(justOutside).confident);
    }

    @Test
    public void 频率格式化保留一位小数() {
        assertEquals("440.0", TunerLogic.formatHz(440.0));
        assertTrue(TunerLogic.formatHz(293.66).startsWith("293.7"));
    }
}
