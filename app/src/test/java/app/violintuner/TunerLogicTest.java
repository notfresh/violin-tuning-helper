package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 判断逻辑单测:音分换算 / 准不准判定 / 认错弦提示。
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

    @Test
    public void 最近弦识别正确() {
        assertEquals("E", TunerLogic.nearestNote(659.25).name);
        assertEquals("A", TunerLogic.nearestNote(440.0).name);
        assertEquals("D", TunerLogic.nearestNote(293.66).name);
        assertEquals("G", TunerLogic.nearestNote(196.0).name);
        // 稍微跑调仍然认得出是哪根弦
        assertEquals("A", TunerLogic.nearestNote(444.0).name);
    }

    @Test
    public void 远离所有弦时不提示换弦() {
        assertNull(TunerLogic.nearestNote(1000.0));
        assertNull(TunerLogic.nearestNote(100.0));
    }

    @Test
    public void 频率格式化保留一位小数() {
        assertEquals("440.0", TunerLogic.formatHz(440.0));
        assertTrue(TunerLogic.formatHz(293.66).startsWith("293.7"));
    }
}
