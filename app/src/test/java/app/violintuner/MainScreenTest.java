package app.violintuner;

import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import app.cash.paparazzi.DeviceConfig;
import app.cash.paparazzi.EnvironmentKt;
import app.cash.paparazzi.Paparazzi;

import org.junit.Rule;
import org.junit.Test;

/**
 * Paparazzi 截图测试 —— 用 layoutlib 在 JVM 上渲染真实布局出真截图(无需 emulator)。
 *
 * 跑法:./gradlew :app:recordPaparazziDebug
 * 产物:app/src/test/snapshots/images/*.png
 */
public class MainScreenTest {

    @Rule
    public Paparazzi paparazzi = new Paparazzi(
            EnvironmentKt.detectEnvironment(), DeviceConfig.PIXEL_5, "app.violintuner");

    /** 自动挡:认出 E 弦,音准已调好。 */
    @Test
    public void auto_inTune() {
        View root = paparazzi.inflate(R.layout.activity_main);
        ((TextView) root.findViewById(R.id.hint)).setText("自动挡:直接拨弦,App 自动认出是哪根弦");
        ((TextView) root.findViewById(R.id.note_display)).setText("E");
        ((TextView) root.findViewById(R.id.target_freq)).setText("标准频率 659.3 Hz");
        ((TextView) root.findViewById(R.id.status)).setText("音准已调好 ✓");
        ((TextView) root.findViewById(R.id.detected_freq)).setText("检测频率 659.3 Hz");
        ((TunerGaugeView) root.findViewById(R.id.gauge)).setCents(0f, true);
        ((Button) root.findViewById(R.id.btn_mode)).setText("自动挡");
        ((Button) root.findViewById(R.id.btn_start)).setText("停止聆听");
        ((Button) root.findViewById(R.id.btn_e))
                .setBackgroundResource(R.drawable.bg_note_button_selected);
        paparazzi.snapshot(root);
    }

    /** 手动挡:选了 A 弦,偏低 18 音分。 */
    @Test
    public void manual_low() {
        View root = paparazzi.inflate(R.layout.activity_main);
        ((TextView) root.findViewById(R.id.hint)).setText("手动挡:先点下面的按钮选弦,再拨弦");
        ((TextView) root.findViewById(R.id.note_display)).setText("A");
        ((TextView) root.findViewById(R.id.target_freq)).setText("标准频率 440.0 Hz");
        ((TextView) root.findViewById(R.id.status)).setText("偏低 18 音分");
        ((TextView) root.findViewById(R.id.detected_freq)).setText("检测频率 434.7 Hz");
        ((TunerGaugeView) root.findViewById(R.id.gauge)).setCents(-18f, false);
        ((Button) root.findViewById(R.id.btn_mode)).setText("手动挡");
        ((Button) root.findViewById(R.id.btn_start)).setText("停止聆听");
        ((Button) root.findViewById(R.id.btn_a))
                .setBackgroundResource(R.drawable.bg_note_button_selected);
        paparazzi.snapshot(root);
    }
}
