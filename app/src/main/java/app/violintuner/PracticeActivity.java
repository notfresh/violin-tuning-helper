package app.violintuner;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * 音准练习模式:一把位,四个手型(G/D/A/E 弦),每弦空弦 + 4 指。
 *
 * 手动挡:先点要练的音,再拉弦,App 判偏差。
 *
 * 判定基准用 {@link PracticeCalibration}:拉一次空弦定出整把琴的 A4,
 * 这样 A=437 或 A=443 的琴都判得准,只反映手指位置准不准。
 */
public class PracticeActivity extends AppCompatActivity implements PitchDetector.Listener {

    private static final int REQ_MIC = 2002;

    private TextView noteDisplay;
    private TextView targetFreqText;
    private TextView statusText;
    private TextView detectedFreqText;
    private TextView calibStatus;
    private Button calibrateBtn;
    private Button applyA4Btn;
    private android.widget.EditText a4Input;
    private Button[][] noteButtons = new Button[4][FingerPosition.NOTES_PER_SHAPE];
    private Button[] positionButtons = new Button[FingerPosition.POSITIONS.length];
    private TunerGaugeView gauge;
    private LevelMeterView levelMeter;

    private final PracticeCalibration calibration = new PracticeCalibration();
    private PitchDetector detector;

    /** 当前选中的目标音;null = 还没选。 */
    private FingerPosition.HandShape selectedShape;
    private int selectedIndex = -1;

    /** 校准模式:此时不听用户选的音,只听空弦 A4。 */
    private boolean calibrating;
    private boolean listening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_practice);

        noteDisplay = findViewById(R.id.note_display);
        targetFreqText = findViewById(R.id.target_freq);
        statusText = findViewById(R.id.status);
        detectedFreqText = findViewById(R.id.detected_freq);
        calibStatus = findViewById(R.id.calib_status);
        calibrateBtn = findViewById(R.id.btn_calibrate);
        applyA4Btn = findViewById(R.id.btn_apply_a4);
        a4Input = findViewById(R.id.input_a4);
        gauge = findViewById(R.id.gauge);
        levelMeter = findViewById(R.id.level_meter);
        fingerShapeView = findViewById(R.id.finger_shape);

        detector = new PitchDetector(this);
        buildShapeChips();
        buildShapeGrid();

        calibrateBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startCalibration();
            }
        });

        applyA4Btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                applyManualA4();
            }
        });

        // 把位按钮:一把位 ~ 四把位
        positionButtons[0] = findViewById(R.id.btn_pos_1);
        positionButtons[1] = findViewById(R.id.btn_pos_2);
        positionButtons[2] = findViewById(R.id.btn_pos_3);
        positionButtons[3] = findViewById(R.id.btn_pos_4);
        for (int i = 0; i < positionButtons.length; i++) {
            final int idx = i;
            positionButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    switchPosition(idx);
                }
            });
        }
        updatePositionButtons();

        ((Button) findViewById(R.id.btn_back)).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        updateCalibStatus();
        statusText.setText(R.string.practice_pick_note);
    }

    /**
     * 手动输入 A4 频率。
     *
     * 这是**主路径** —— 不用安静环境、不用拉弦,知道多少填多少。
     * 拉空弦实测只是备用手段(环境噪音大时容易失败)。
     */
    private void applyManualA4() {
        String raw = a4Input.getText().toString().trim();
        if (raw.isEmpty()) {
            statusText.setText(R.string.practice_a4_empty);
            statusText.setTextColor(ContextCompat.getColor(this, R.color.off_pitch));
            return;
        }

        double freq;
        try {
            freq = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            statusText.setText(getString(R.string.practice_a4_invalid,
                    (int) PracticeCalibration.A4_MIN, (int) PracticeCalibration.A4_MAX));
            statusText.setTextColor(ContextCompat.getColor(this, R.color.off_pitch));
            return;
        }

        if (!PracticeCalibration.isValidA4(freq)) {
            statusText.setText(getString(R.string.practice_a4_invalid,
                    (int) PracticeCalibration.A4_MIN, (int) PracticeCalibration.A4_MAX));
            statusText.setTextColor(ContextCompat.getColor(this, R.color.off_pitch));
            return;
        }

        calibration.setManualA4(freq);
        updateCalibStatus();
        statusText.setText(getString(R.string.practice_manual_set,
                TunerLogic.formatHz(calibration.a4())));
        statusText.setTextColor(ContextCompat.getColor(this, R.color.in_tune));
        refreshSelectedReference();
        hideKeyboard();
    }

    /** 基准变了,刷新已选中音的参考频率显示。 */
    private void refreshSelectedReference() {
        if (selectedShape != null) {
            targetFreqText.setText(getString(R.string.target_freq,
                    TunerLogic.formatHz(calibration.reference(selectedShape, selectedIndex))));
        }
    }

    private void hideKeyboard() {
        try {
            android.view.inputmethod.InputMethodManager imm =
                    (android.view.inputmethod.InputMethodManager)
                            getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && a4Input.hasFocus()) {
                imm.hideSoftInputFromWindow(a4Input.getWindowToken(), 0);
                a4Input.clearFocus();
            }
        } catch (Exception ignored) {
            // 收键盘失败不影响功能
        }
    }

    /** 当前把位索引。 */
    private int positionIndex = 0;

    /** 手型选择按钮(4 个)。 */
    private Button[] shapeButtons = new Button[FingerPosition.STRINGS_PER_POSITION];

    /** 手指示意图。 */
    private FingerShapeView fingerShapeView;

    /**
     * 生成手型选择按钮 —— 4 个手型,每个显示弦名 + 升降号。
     *
     * 手指关系(指距)在同一把位里四根弦是**完全相同**的,
     * 所以整体显示一次(见 shape_title),不在每个按钮里重复。
     *
     * 四个手型之所以要分开练,正是因为落在不同弦上时**升降号不同** ——
     * 有的手要伸得更开,手指关系一样但手型感觉不同。
     */
    private void buildShapeChips() {
        LinearLayout row = findViewById(R.id.shape_row);
        row.removeAllViews();

        FingerPosition.Position pos = FingerPosition.POSITIONS[positionIndex];

        // 顶部一行:这个把位的手指关系 + 哪个指头靠(四根弦共用)
        TextView title = findViewById(R.id.shape_title);
        title.setText(getString(R.string.practice_shape_title,
                pos.intervalPattern(), pos.closeFingers()));

        for (int s = 0; s < pos.shapes.length; s++) {
            final FingerPosition.HandShape shape = pos.shapes[s];
            final int shapeIndex = s;

            Button b = new Button(this);
            // 手型 = 这 5 个音的音名(带升降号),一眼看出形状
            b.setText(shape.stringName + " 弦\n" + shape.noteNamesShort());
            b.setTextSize(11f);
            b.setBackgroundResource(R.drawable.bg_position_button);
            b.setAllCaps(false);
            b.setStateListAnimator(null);
            b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, dp(4), 0, dp(4));
            b.setMinHeight(0);
            b.setMinWidth(0);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectShape(shapeIndex);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(dp(2), 0, dp(2), 0);
            row.addView(b, lp);
            shapeButtons[s] = b;
        }
        updateShapeChips();
    }

    /** 更新手型按钮的选中状态。 */
    private void updateShapeChips() {
        for (int s = 0; s < shapeButtons.length; s++) {
            if (shapeButtons[s] == null) {
                continue;
            }
            boolean on = selectedShape != null
                    && FingerPosition.POSITIONS[positionIndex].shapes[s].stringName
                    .equals(selectedShape.stringName);
            shapeButtons[s].setSelected(on);
        }
        updateFingerDiagram();
    }

    /**
     * 更新手指示意图:画出 4 个指头,靠近的那两个高亮。
     *
     * 选中手型时显示那个手型的形状;没选中就显示当前把位的通用形状。
     */
    private void updateFingerDiagram() {
        if (fingerShapeView == null) {
            return;
        }
        FingerPosition.HandShape shape = selectedShape != null
                ? selectedShape
                : FingerPosition.POSITIONS[positionIndex].shapes[0];
        int[] semitones = new int[4];
        for (int i = 0; i < 4; i++) {
            semitones[i] = shape.notes[i + 1].semitones;   // 1~4 指相对空弦
        }
        fingerShapeView.setShape(semitones, shape.closeFingerIndex());
    }

    /** 动态生成 4 手型 × 5 音的按钮网格。 */
    private void buildShapeGrid() {
        LinearLayout container = findViewById(R.id.shapes_container);
        container.removeAllViews();

        FingerPosition.Position pos = FingerPosition.POSITIONS[positionIndex];
        for (int s = 0; s < pos.shapes.length; s++) {
            final FingerPosition.HandShape shape = pos.shapes[s];
            final int shapeIndex = s;

            // 弦名标题 —— 后面标出这个手型带的升降号
            TextView label = new TextView(this);
            label.setText(shape.stringName + " 弦   " + shape.accidentalSummary());
            label.setTextSize(12f);
            label.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            label.setPadding(0, dp(10), 0, dp(4));
            // 手型标题做成可点的:点一下选中这个手型
            label.setClickable(true);
            label.setFocusable(true);
            label.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectShape(shapeIndex);
                }
            });
            container.addView(label);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int n = 0; n < FingerPosition.NOTES_PER_SHAPE; n++) {
                final int noteIndex = n;
                Button b = new Button(this);
                b.setText(shape.notes[n].name);
                b.setTextSize(13f);
                b.setBackgroundResource(R.drawable.bg_practice_note);
                b.setAllCaps(false);
                b.setStateListAnimator(null);
                // 按钮默认样式会把文字挤到左上角,显式指定基础样式 + 居中
                b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                b.setGravity(Gravity.CENTER);
                b.setPadding(0, 0, 0, 0);
                b.setMinHeight(0);
                b.setMinWidth(0);
                b.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        selectTarget(shapeIndex, noteIndex);
                    }
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                lp.setMargins(dp(3), 0, dp(3), 0);
                row.addView(b, lp);
                noteButtons[s][n] = b;
            }
            container.addView(row);
        }
    }

    /**
     * 选中一个手型(某根弦),但不指定具体音。
     *
     * 用途:用户想先定"练哪根弦的手型",再挑音。
     * 选中后整行的音按钮高亮一圈,显示区显示弦名,提示去点具体的音。
     */
    private void selectShape(int shapeIndex) {
        FingerPosition.HandShape shape = FingerPosition.POSITIONS[positionIndex].shapes[shapeIndex];
        selectedShape = shape;
        selectedIndex = -1;   // 还没选具体的音
        highlightSelected();
        updateShapeChips();

        noteDisplay.setText(shape.stringName + " 弦");
        targetFreqText.setText(getString(R.string.practice_pick_finger,
                shape.stringName + " 弦 · " + shape.accidentalSummary()));
        gauge.setCents(0f, false);
        statusText.setText(R.string.practice_pick_note);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        detectedFreqText.setText("");

        if (!listening) {
            startListeningIfNeeded();
        }
    }

    /** 选中要练的音。 */
    private void selectTarget(int shapeIndex, int noteIndex) {
        selectedShape = FingerPosition.POSITIONS[positionIndex].shapes[shapeIndex];
        selectedIndex = noteIndex;
        highlightSelected();
        updateShapeChips();

        noteDisplay.setText(selectedShape.notes[noteIndex].name);
        targetFreqText.setText(getString(R.string.target_freq_with_string,
                selectedShape.stringName + " 弦",
                TunerLogic.formatHz(calibration.reference(selectedShape, noteIndex))));
        gauge.setCents(0f, false);
        statusText.setText(R.string.status_listening);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        detectedFreqText.setText("");

        if (!listening) {
            startListeningIfNeeded();
        }
    }

    /** 高亮当前选中的按钮。 */
    private void highlightSelected() {
        FingerPosition.Position pos = FingerPosition.POSITIONS[positionIndex];
        for (int s = 0; s < noteButtons.length; s++) {
            boolean sameShape = selectedShape != null
                    && pos.shapes[s].stringName.equals(selectedShape.stringName);
            for (int n = 0; n < noteButtons[s].length; n++) {
                // 选了整个手型时,整行都亮;选了具体音时只亮那个音
                noteButtons[s][n].setSelected(sameShape
                        && (selectedIndex < 0 || n == selectedIndex));
            }
        }
    }

    /**
     * 切换把位:重建网格,并把当前选中的音保持为"同弦同指"(如果新把位也有)。
     */
    private void switchPosition(int newIndex) {
        if (newIndex < 0 || newIndex >= FingerPosition.POSITIONS.length
                || newIndex == positionIndex) {
            return;
        }
        String keepString = selectedShape != null ? selectedShape.stringName : null;
        int keepFinger = selectedIndex;

        positionIndex = newIndex;
        buildShapeChips();
        buildShapeGrid();
        updatePositionButtons();

        // 尽量保持选中同一个弦的同一个指
        if (keepString != null) {
            FingerPosition.Position pos = FingerPosition.POSITIONS[positionIndex];
            for (int s = 0; s < pos.shapes.length; s++) {
                if (pos.shapes[s].stringName.equals(keepString)) {
                    if (keepFinger < 0) {
                        // 之前只选了手型,继续只选手型
                        selectShape(s);
                    } else {
                        selectTarget(s, Math.min(keepFinger, pos.shapes[s].notes.length - 1));
                    }
                    return;
                }
            }
        }
        // 没有保持的,清空选择
        selectedShape = null;
        selectedIndex = -1;
        highlightSelected();
        noteDisplay.setText("—");
        targetFreqText.setText("");
        statusText.setText(R.string.practice_pick_note);
    }

    /** 更新把位按钮的选中状态。 */
    private void updatePositionButtons() {
        for (int i = 0; i < positionButtons.length; i++) {
            positionButtons[i].setSelected(i == positionIndex);
        }
    }

    /** 开始校准:听空弦 A4,用实测频率定基准。 */
    private void startCalibration() {
        if (!startListeningIfNeeded()) {
            return;
        }
        calibrating = true;
        statusText.setText(R.string.practice_calibrate_prompt);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        detectedFreqText.setText("");
        gauge.setCents(0f, false);
    }

    /** 确保麦克风在监听;权限未授予时申请并返回 false。 */
    private boolean startListeningIfNeeded() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return false;
        }
        if (!detector.isRunning()) {
            detector.start();
        }
        listening = true;
        return true;
    }

    @Override
    public void onPitch(double frequencyHz, double rms, boolean silence) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!listening) {
                    return;
                }
                levelMeter.setLevel(PitchDetector.levelPercent(rms), !silence);

                if (silence) {
                    statusText.setText(R.string.status_silent);
                    statusText.setTextColor(ContextCompat.getColor(PracticeActivity.this,
                            R.color.text_secondary));
                    detectedFreqText.setText("");
                    gauge.setCents(0f, false);
                    return;
                }

                detectedFreqText.setText(
                        getString(R.string.detected_freq, TunerLogic.formatHz(frequencyHz)));

                if (calibrating) {
                    handleCalibration(frequencyHz);
                } else if (selectedShape != null && selectedIndex >= 0) {
                    handlePractice(frequencyHz);
                } else if (selectedShape != null) {
                    // 只选了手型还没选具体音:显示检测频率,提示去点音
                    statusText.setText(R.string.practice_pick_note);
                    statusText.setTextColor(ContextCompat.getColor(PracticeActivity.this,
                            R.color.text_secondary));
                    gauge.setCents(0f, false);
                }
            }
        });
    }

    /**
     * 校准:用实测空弦频率反推 A4 基准。
     *
     * 安全检查见 {@link PracticeCalibration#isPlausibleA4(double)}:
     * 拉错弦会把整个基准带偏,而且后面 20 个音全部判错却不报错 —— 必须挡掉。
     */
    private void handleCalibration(double measuredOpenFreq) {
        if (!PracticeCalibration.isPlausibleA4(measuredOpenFreq)) {
            // 明显不是 A 弦空弦 —— 不接受,提示用户
            calibrating = false;
            statusText.setText(R.string.practice_calibrate_wrong_note);
            statusText.setTextColor(ContextCompat.getColor(this, R.color.off_pitch));
            return;
        }

        calibration.calibrate(measuredOpenFreq, 0);
        calibrating = false;
        updateCalibStatus();
        // 实测值同步到输入框,用户能看到并直接改
        a4Input.setText(TunerLogic.formatHz(calibration.a4()));
        statusText.setText(getString(R.string.practice_calibrate_done,
                TunerLogic.formatHz(calibration.a4())));
        statusText.setTextColor(ContextCompat.getColor(this, R.color.in_tune));
        // 校准后如果已经选了音,刷新它的参考频率
        refreshSelectedReference();
    }

    /** 练习:按用户选的音算偏差。 */
    private void handlePractice(double detectedHz) {
        double reference = calibration.reference(selectedShape, selectedIndex);
        double cents = TunerLogic.centsOff(detectedHz, reference);
        TunerLogic.Verdict verdict = TunerLogic.verdict(cents);
        boolean inTune = verdict == TunerLogic.Verdict.IN_TUNE;

        gauge.setCents((float) cents, inTune);
        if (inTune) {
            statusText.setText(R.string.status_in_tune);
            statusText.setTextColor(ContextCompat.getColor(PracticeActivity.this, R.color.in_tune));
        } else if (verdict == TunerLogic.Verdict.LOW) {
            statusText.setText(getString(R.string.status_low, (int) Math.round(-cents)));
            statusText.setTextColor(ContextCompat.getColor(PracticeActivity.this, R.color.off_pitch));
        } else {
            statusText.setText(getString(R.string.status_high, (int) Math.round(cents)));
            statusText.setTextColor(ContextCompat.getColor(PracticeActivity.this, R.color.off_pitch));
        }
    }

    private void updateCalibStatus() {
        switch (calibration.source()) {
            case MANUAL:
                calibStatus.setText(getString(R.string.practice_manual_set,
                        TunerLogic.formatHz(calibration.a4())));
                break;
            case MEASURED:
                calibStatus.setText(getString(R.string.practice_calibrated,
                        TunerLogic.formatHz(calibration.a4())));
                break;
            default:
                calibStatus.setText(R.string.practice_not_calibrated);
                break;
        }
    }

    @Override
    public void onError(final String reason) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                listening = false;
                calibrating = false;
                statusText.setText(reason);
                statusText.setTextColor(ContextCompat.getColor(PracticeActivity.this,
                        R.color.off_pitch));
                Toast.makeText(PracticeActivity.this, reason, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_MIC) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListeningIfNeeded();
        } else {
            Toast.makeText(this, R.string.perm_denied_toast, Toast.LENGTH_SHORT).show();
            statusText.setText(R.string.status_permission_denied);
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        detector.stop();
        super.onDestroy();
    }
}
