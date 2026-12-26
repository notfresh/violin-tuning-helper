package app.violintuner;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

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
        assertEquals(659.25, cal.reference(FingerPosition.POSITIONS[0].shapes[3], 0), 0.01);
    }

    @Test
    public void 校准后基准跟随实测空弦() {
        PracticeCalibration cal = new PracticeCalibration();
        // 实测 A 弦空弦是 437Hz
        cal.calibrate(437.0, 0);
        assertTrue(cal.isCalibrated());
        assertEquals(437.0, cal.a4(), EPS);
        assertEquals(437.0, cal.reference(FingerPosition.POSITIONS[0].shapes[2], 0), EPS);
    }

    @Test
    public void 校准后其他手型也跟着变() {
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        // E 弦空弦应 = 437 * 2^(7/12)
        double expected = 437.0 * Math.pow(2, 7.0 / 12.0);
        assertEquals(expected, cal.reference(FingerPosition.POSITIONS[0].shapes[3], 0), 0.01);
        // G 弦空弦应 = 437 * 2^(-14/12)
        double expectedG = 437.0 * Math.pow(2, -14.0 / 12.0);
        assertEquals(expectedG, cal.reference(FingerPosition.POSITIONS[0].shapes[0], 0), 0.01);
    }

    @Test
    public void 校准后各音之间的相对关系不变() {
        // 校准只改整体基准,不改变手型内部的音程关系
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        FingerPosition.HandShape a = FingerPosition.POSITIONS[0].shapes[2];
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

    // ---- 校准时的防呆:拉错弦必须被挡掉 ----

    @Test
    public void 拉a弦空弦可以校准() {
        assertTrue(PracticeCalibration.isPlausibleA4(440.0));
        assertTrue(PracticeCalibration.isPlausibleA4(437.0));
        assertTrue(PracticeCalibration.isPlausibleA4(443.0));
        assertTrue(PracticeCalibration.isPlausibleA4(445.0));
    }

    @Test
    public void 拉错弦不能校准() {
        // 拉 D 弦空弦
        assertFalse(PracticeCalibration.isPlausibleA4(293.66));
        // 拉 E 弦空弦
        assertFalse(PracticeCalibration.isPlausibleA4(659.25));
        // 拉 G 弦空弦
        assertFalse(PracticeCalibration.isPlausibleA4(196.0));
        // 拉 E 弦第一指
        assertFalse(PracticeCalibration.isPlausibleA4(698.46));
        // 无效输入
        assertFalse(PracticeCalibration.isPlausibleA4(0));
        assertFalse(PracticeCalibration.isPlausibleA4(-100));
    }

    @Test
    public void 校准范围覆盖真实小提琴的空弦音准() {
        // 真实小提琴 A4 大约 435~445Hz,这些都必须能校准
        for (double f = 435.0; f <= 445.0; f += 0.5) {
            assertTrue("A4=" + f + " 应该能校准", PracticeCalibration.isPlausibleA4(f));
        }
    }

    @Test
    public void 校准后偏差判定仍然准确() {
        // 校准到 437 之后,拉 437Hz 应该判定为"准"
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        double reference = cal.reference(FingerPosition.POSITIONS[0].shapes[2], 0);
        double cents = TunerLogic.centsOff(437.0, reference);
        assertEquals(0.0, cents, 0.1);
        assertEquals(TunerLogic.Verdict.IN_TUNE, TunerLogic.verdict(cents));
    }

    // ---- 手动输入 A4(主路径) ----

    @Test
    public void 手动设置a四基准() {
        PracticeCalibration cal = new PracticeCalibration();
        cal.setManualA4(441.5);
        assertTrue(cal.isCalibrated());
        assertEquals(441.5, cal.a4(), EPS);
        assertEquals(PracticeCalibration.Source.MANUAL, cal.source());
    }

    @Test
    public void 手动设置的基准影响所有参考频率() {
        PracticeCalibration cal = new PracticeCalibration();
        cal.setManualA4(441.5);
        // A 弦空弦 = 441.5
        assertEquals(441.5, cal.reference(FingerPosition.POSITIONS[0].shapes[2], 0), EPS);
        // E 弦空弦 = 441.5 * 2^(7/12)
        double expectedE = 441.5 * Math.pow(2, 7.0 / 12.0);
        assertEquals(expectedE, cal.reference(FingerPosition.POSITIONS[0].shapes[3], 0), 0.01);
    }

    @Test
    public void 手动输入超出范围会被拒绝() {
        PracticeCalibration cal = new PracticeCalibration();
        // 太低
        try {
            cal.setManualA4(300.0);
            fail("应该抛异常");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
        // 太高
        try {
            cal.setManualA4(2000.0);
            fail("应该抛异常");
        } catch (IllegalArgumentException expected) {
            // 预期
        }
        // 拒绝后状态不变
        assertEquals(440.0, cal.a4(), EPS);
        assertFalse(cal.isCalibrated());
    }

    @Test
    public void 手动输入的合法范围() {
        assertTrue(PracticeCalibration.isValidA4(415.0));
        assertTrue(PracticeCalibration.isValidA4(465.0));
        assertTrue(PracticeCalibration.isValidA4(440.0));
        assertFalse(PracticeCalibration.isValidA4(414.9));
        assertFalse(PracticeCalibration.isValidA4(465.1));
        assertFalse(PracticeCalibration.isValidA4(0));
        assertFalse(PracticeCalibration.isValidA4(-440));
    }

    @Test
    public void 手动设置覆盖实测结果() {
        PracticeCalibration cal = new PracticeCalibration();
        cal.calibrate(437.0, 0);
        assertEquals(PracticeCalibration.Source.MEASURED, cal.source());
        cal.setManualA4(441.0);
        assertEquals(PracticeCalibration.Source.MANUAL, cal.source());
        assertEquals(441.0, cal.a4(), EPS);
    }

    @Test
    public void 基准来源能区分() {
        PracticeCalibration cal = new PracticeCalibration();
        assertEquals(PracticeCalibration.Source.DEFAULT, cal.source());
        assertFalse(cal.isCalibrated());
        cal.setManualA4(442.0);
        assertEquals(PracticeCalibration.Source.MANUAL, cal.source());
        cal.reset();
        assertEquals(PracticeCalibration.Source.DEFAULT, cal.source());
        assertFalse(cal.isCalibrated());
    }
}
