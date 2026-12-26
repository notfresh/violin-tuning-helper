package app.violintuner;

import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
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

    /** 练习模式:一把位,4 手型 × 5 音的网格。 */
    @Test
    public void practice_screen() {
        View root = paparazzi.inflate(R.layout.activity_practice);
        ((TextView) root.findViewById(R.id.note_display)).setText("C♯5");
        ((TextView) root.findViewById(R.id.target_freq)).setText("标准频率 554.4 Hz");
        ((TextView) root.findViewById(R.id.status)).setText("偏低 12 音分");
        ((TextView) root.findViewById(R.id.detected_freq)).setText("检测频率 549.9 Hz");
        ((TextView) root.findViewById(R.id.calib_status)).setText("已校准 A4 = 440.0 Hz");
        ((TunerGaugeView) root.findViewById(R.id.gauge)).setCents(-12f, false);

        // 动态生成手型按钮和网格,和 PracticeActivity 里一样
        FingerPosition.Position pos = FingerPosition.POSITIONS[0];
        ((TextView) root.findViewById(R.id.shape_title)).setText(
                "手型 " + pos.intervalPattern() + " · " + pos.closeFingers()
                        + "(四根弦相同)· 下面按升降号选");
        LinearLayout chipRow = root.findViewById(R.id.shape_row);
        chipRow.removeAllViews();
        for (int s = 0; s < pos.shapes.length; s++) {
            FingerPosition.HandShape shape = pos.shapes[s];
            Button chip = new Button(root.getContext());
            chip.setText(shape.stringName + " 弦\n" + shape.noteNamesShort());
            chip.setTextSize(11f);
            chip.setAllCaps(false);
            chip.setBackgroundResource(R.drawable.bg_position_button);
            chip.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, 4, 0, 4);
            chip.setMinHeight(0);
            chip.setMinWidth(0);
            chip.setSelected(s == 2);
            chipRow.addView(chip, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }

        LinearLayout container = root.findViewById(R.id.shapes_container);
        container.removeAllViews();
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[0].shapes) {
            TextView label = new TextView(root.getContext());
            label.setText(shape.stringName + " 弦   " + shape.accidentalSummary());
            label.setTextSize(13f);
            container.addView(label);

            LinearLayout row = new LinearLayout(root.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (FingerPosition.Note note : shape.notes) {
                Button b = new Button(root.getContext());
                b.setText(note.name);
                b.setTextSize(13f);
                b.setAllCaps(false);
                b.setBackgroundResource(R.drawable.bg_practice_note);
                b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                b.setGravity(Gravity.CENTER);
                b.setPadding(0, 0, 0, 0);
                b.setMinHeight(0);
                b.setMinWidth(0);
                b.setSelected("C♯5".equals(note.name));
                row.addView(b, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            container.addView(row);
        }
        // 一把位选中
        ((Button) root.findViewById(R.id.btn_pos_1)).setSelected(true);
        // 手指示意图:一把位 2指与3指靠
        FingerPosition.HandShape demoShape = FingerPosition.POSITIONS[0].shapes[2];
        int[] demoSemis = new int[4];
        for (int i = 0; i < 4; i++) {
            demoSemis[i] = demoShape.notes[i + 1].semitones;
        }
        ((FingerShapeView) root.findViewById(R.id.finger_shape))
                .setShape(demoSemis, demoShape.closeFingerIndex());
        paparazzi.snapshot(root);
    }

    /** 练习模式:四把位选中状态 + 该把位的网格。 */
    @Test
    public void practice_fourth_position() {
        View root = paparazzi.inflate(R.layout.activity_practice);
        ((TextView) root.findViewById(R.id.note_display)).setText("E6");
        ((TextView) root.findViewById(R.id.target_freq)).setText("标准频率 1318.5 Hz");
        ((TextView) root.findViewById(R.id.status)).setText("音准已调好 ✓");
        ((TextView) root.findViewById(R.id.detected_freq)).setText("检测频率 1318.9 Hz");
        ((TextView) root.findViewById(R.id.calib_status)).setText("已设置 A4 = 441.0 Hz");
        ((TunerGaugeView) root.findViewById(R.id.gauge)).setCents(0f, true);

        FingerPosition.Position pos4 = FingerPosition.POSITIONS[3];
        ((TextView) root.findViewById(R.id.shape_title)).setText(
                "手型 " + pos4.intervalPattern() + " · " + pos4.closeFingers()
                        + "(四根弦相同)· 下面按升降号选");
        LinearLayout chipRow4 = root.findViewById(R.id.shape_row);
        chipRow4.removeAllViews();
        for (int s = 0; s < pos4.shapes.length; s++) {
            FingerPosition.HandShape shape = pos4.shapes[s];
            Button chip = new Button(root.getContext());
            chip.setText(shape.stringName + " 弦\n" + shape.noteNamesShort());
            chip.setTextSize(11f);
            chip.setAllCaps(false);
            chip.setBackgroundResource(R.drawable.bg_position_button);
            chip.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, 4, 0, 4);
            chip.setMinHeight(0);
            chip.setMinWidth(0);
            chip.setSelected(s == 3);
            chipRow4.addView(chip, new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }

        LinearLayout container = root.findViewById(R.id.shapes_container);
        container.removeAllViews();
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[3].shapes) {
            TextView label = new TextView(root.getContext());
            label.setText(shape.stringName + " 弦   " + shape.accidentalSummary());
            label.setTextSize(13f);
            container.addView(label);

            LinearLayout row = new LinearLayout(root.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (FingerPosition.Note note : shape.notes) {
                Button b = new Button(root.getContext());
                b.setText(note.name);
                b.setTextSize(13f);
                b.setAllCaps(false);
                b.setBackgroundResource(R.drawable.bg_practice_note);
                b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                b.setGravity(Gravity.CENTER);
                b.setPadding(0, 0, 0, 0);
                b.setMinHeight(0);
                b.setMinWidth(0);
                b.setSelected("E6".equals(note.name));
                row.addView(b, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            }
            container.addView(row);
        }
        // 四把位选中
        ((Button) root.findViewById(R.id.btn_pos_4)).setSelected(true);
        paparazzi.snapshot(root);
    }
}
