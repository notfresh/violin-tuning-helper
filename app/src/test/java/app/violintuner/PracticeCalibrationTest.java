package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * 校准逻辑:用实测空弦频率定出 A4 基准,这样 A=437 / A=443 的琴都判得准。
 */
public class PracticeCalibrationTest {

    private static final double EPS = 0.01;

    @Test
    public void 未校准时按a四四百四十算() {
        PracticeCalibration cal = new PracticeCalibration();
        assertFalse(cal.isCalibrated());
        assertEquals(440.0, cal.a4(), EPS);
        assertEquals(659.25, cal.reference(FingerPosition.FIRST_POSITION[3], 0), 0.01);
    }

    @Test
    public void 校准后基准跟随实测空弦() {
        PracticeCalibration cal = new PracticeCalibration();
        // 实测 A 弦空弦是 437Hz
        cal.calibrate(437.0, 0);
        assertTrue(cal.isCalibrated());
        assertEquals(437.0, cal.a4(), EPS);
        assertEquals(437.0, cal.reference(FingerPosition.FIRST_POSITION[2], 0), EPS);
    }

    @Test
    public void 校准后其他手型也跟着变() {
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        // E 弦空弦应 = 437 * 2^(7/12)
        double expected = 437.0 * Math.pow(2, 7.0 / 12.0);
        assertEquals(expected, cal.reference(FingerPosition.FIRST_POSITION[3], 0), 0.01);
        // G 弦空弦应 = 437 * 2^(-14/12)
        double expectedG = 437.0 * Math.pow(2, -14.0 / 12.0);
        assertEquals(expectedG, cal.reference(FingerPosition.FIRST_POSITION[0], 0), 0.01);
    }

    @Test
    public void 校准后各音之间的相对关系不变() {
        // 校准只改整体基准,不改变手型内部的音程关系
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        FingerPosition.HandShape a = FingerPosition.FIRST_POSITION[2];
        double open = cal.reference(a, 0);
        double fourth = cal.reference(a, 4);
        assertEquals(700.0, TunerLogic.centsOff(fourth, open), 0.1);
    }

    @Test
    public void 用非a弦校准也能反推a四() {
        // 用 E 弦空弦(比 A4 高 7 个半音)校准
        PracticeCalibration cal = new PracticeCalibration();
        double measuredE = 660.0 * Math.pow(2, 7.0 / 12.0);
        cal.calibrate(measuredE, 7);
        assertEquals(660.0, cal.a4(), EPS);
    }

    @Test
    public void 重置回到未校准状态() {
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        cal.reset();
        assertFalse(cal.isCalibrated());
        assertEquals(440.0, cal.a4(), EPS);
    }

    @Test
    public void 校准后偏差判定仍然准确() {
        // 校准到 437 之后,拉 437Hz 应该判定为"准"
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        double reference = cal.reference(FingerPosition.FIRST_POSITION[2], 0);
        double cents = TunerLogic.centsOff(437.0, reference);
        assertEquals(0.0, cents, 0.1);
        assertEquals(TunerLogic.Verdict.IN_TUNE, TunerLogic.verdict(cents));
    }
}
