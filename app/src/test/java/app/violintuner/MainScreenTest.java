package app.violintuner;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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
        buildPracticeRow(root);
        paparazzi.snapshot(root);
    }

    /**
     * 主页的音准练习入口行 —— 和 MainActivity.buildPracticeEntries 一致。
     */
    private static void buildPracticeRow(View root) {
        LinearLayout row = root.findViewById(R.id.practice_row);
        row.removeAllViews();
        FingerPosition.Position[] positions = FingerPosition.POSITIONS;
        for (int p = 0; p < positions.length; p++) {
            Button b = new Button(root.getContext());
            b.setText("练习 · " + positions[p].name);
            b.setTextSize(15f);
            b.setAllCaps(false);
            b.setBackgroundResource(R.drawable.bg_mode_button);
            b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, 0, 0, 0);
            b.setMinHeight(0);
            b.setMinWidth(0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(0, 0, dp(root.getContext(), 4), 0);
            row.addView(b, lp);
        }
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
        buildPracticeRow(root);
        paparazzi.snapshot(root);
    }

    /** dp 转 px。 */
    private static int dp(android.content.Context ctx, int value) {
        return (int) (value * ctx.getResources().getDisplayMetrics().density);
    }

    /** 练习模式:一把位,4 手型 × 5 音的网格。 */
    @Test
    public void practice_screen() {
        snapshotPractice(0);
    }

    /** 练习模式:三把位(四指均匀展开,没有靠拢的指头)。 */
    @Test
    public void practice_third_position() {
        snapshotPractice(1);
    }

    /**
     * 渲染指定把位的练习界面。
     *
     * @param positionIndex 把位下标(0=一把位,1=三把位)
     */
    private void snapshotPractice(int positionIndex) {
        View root = paparazzi.inflate(R.layout.activity_practice);
        ((TextView) root.findViewById(R.id.note_display)).setText(
                positionIndex == 0 ? "C♯5" : "E5");
        ((TextView) root.findViewById(R.id.target_freq)).setText("标准频率 554.4 Hz");
        ((TextView) root.findViewById(R.id.status)).setText("偏低 12 音分");
        ((TextView) root.findViewById(R.id.detected_freq)).setText("检测频率 549.9 Hz");
        ((TextView) root.findViewById(R.id.calib_status)).setText("已校准 A4 = 440.0 Hz");
        ((TunerGaugeView) root.findViewById(R.id.gauge)).setCents(-12f, false);

        // 动态生成手型按钮和网格,和 PracticeActivity 里一样
        FingerPosition.Position pos = FingerPosition.POSITIONS[positionIndex];
        ((TextView) root.findViewById(R.id.title)).setText(
                "音准练习 · " + pos.name);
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
        for (FingerPosition.HandShape shape : FingerPosition.POSITIONS[positionIndex].shapes) {
            // 弦名 + 升降号,与音按钮同一行(和生产代码一致)
            TextView label = new TextView(root.getContext());
            label.setText(shape.stringName + "\n" + shape.accidentalSummary());
            label.setTextSize(10f);
            label.setGravity(Gravity.CENTER);
            label.setIncludeFontPadding(false);

            LinearLayout row = new LinearLayout(root.getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(root.getContext(), 60)));
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    dp(root.getContext(), 38), dp(root.getContext(), 58));
            labelLp.setMargins(0, dp(root.getContext(), 2), dp(root.getContext(), 3), dp(root.getContext(), 2));
            row.addView(label, labelLp);
            for (FingerPosition.Note note : shape.notes) {
                Button b = new Button(root.getContext());
                b.setText(note.name);
                b.setTextSize(12f);
                b.setAllCaps(false);
                b.setBackgroundResource(R.drawable.bg_practice_note);
                b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                b.setGravity(Gravity.CENTER);
                b.setPadding(0, 0, 0, 0);
                b.setMinHeight(0);
                b.setMinWidth(0);
                b.setSelected((positionIndex == 0 ? "C♯5" : "E5").equals(note.name));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, dp(root.getContext(), 58), 1f);
                lp.setMargins(dp(root.getContext(), 4), dp(root.getContext(), 1), dp(root.getContext(), 4), dp(root.getContext(), 1));
                row.addView(b, lp);
            }
            container.addView(row);
        }
        // 手指示意图:按把位自动高亮靠近的指头(三把位没有靠近的)
        FingerPosition.HandShape demoShape = FingerPosition.POSITIONS[positionIndex].shapes[2];
        int[] demoSemis = new int[4];
        for (int i = 0; i < 4; i++) {
            demoSemis[i] = demoShape.notes[i + 1].semitones;
        }
        ((FingerShapeView) root.findViewById(R.id.finger_shape))
                .setShape(demoSemis, demoShape.closeFingerIndex());
        paparazzi.snapshot(root);
    }

}
