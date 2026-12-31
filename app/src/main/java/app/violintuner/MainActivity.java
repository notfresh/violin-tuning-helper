package app.violintuner;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * 主界面。
 *
 * 两种挡位:
 * - **自动挡(默认)**:不用选弦,拨哪根弦 App 自动认出。启动即开始聆听。
 * - **手动挡**:保留原来的四个按钮,自己选要调的弦。
 *
 * 挡位切换由 {@link #btn_mode} 一个按钮控制,不单独存两套界面。
 */
public class MainActivity extends AppCompatActivity implements PitchDetector.Listener {

    private static final int REQ_MIC = 1001;
    /** 指针平滑窗口(帧),中值滤波抑制抖动。 */
    private static final int SMOOTH_WINDOW = 5;

    /** 调音模式。 */
    private enum Mode {
        AUTO, MANUAL
    }

    private TextView noteDisplay;
    private TextView targetFreqText;
    private TextView statusText;
    private TextView detectedFreqText;
    private TextView suggestText;
    private TextView hintText;
    private TunerGaugeView gauge;
    private LevelMeterView levelMeter;
    private Button startBtn;
    private Button modeBtn;
    /** 音准练习入口行:每个把位一个按钮,运行时生成。 */
    private LinearLayout practiceRow;
    private Button[] noteButtons;

    private PitchDetector detector;
    private TunerLogic.Note target = TunerLogic.NOTES[0];
    private Mode mode = Mode.AUTO;
    private boolean listening;

    private final PitchDetector.Smoother smoother = new PitchDetector.Smoother(SMOOTH_WINDOW);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        noteDisplay = findViewById(R.id.note_display);
        targetFreqText = findViewById(R.id.target_freq);
        statusText = findViewById(R.id.status);
        detectedFreqText = findViewById(R.id.detected_freq);
        suggestText = findViewById(R.id.suggest);
        hintText = findViewById(R.id.hint);
        gauge = findViewById(R.id.gauge);
        levelMeter = findViewById(R.id.level_meter);
        startBtn = findViewById(R.id.btn_start);
        modeBtn = findViewById(R.id.btn_mode);
        practiceRow = findViewById(R.id.practice_row);

        noteButtons = new Button[]{
                findViewById(R.id.btn_e),
                findViewById(R.id.btn_a),
                findViewById(R.id.btn_d),
                findViewById(R.id.btn_g)
        };
        for (int i = 0; i < noteButtons.length; i++) {
            final int index = i;
            noteButtons[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectNote(TunerLogic.NOTES[index]);
                }
            });
        }

        startBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (listening) {
                    stopListening();
                } else {
                    startListening();
                }
            }
        });

        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mode == Mode.AUTO) {
                    switchToManual();
                } else {
                    switchToAuto();
                }
            }
        });

        buildPracticeEntries();

        detector = new PitchDetector(this);

        TextView version = findViewById(R.id.version);
        version.setText("版本 " + BuildConfig.VERSION_NAME);

        // 默认自动挡,启动即聆听 —— 不需要点"开始聆听"
        switchToAuto();
        startListening();
    }

    /**
     * 生成音准练习入口 —— 每个把位一个按钮。
     *
     * 按 FingerPosition.POSITIONS 生成,所以数据层加一个把位,
     * 这里自动多一个按钮,不用改界面代码。
     */
    private void buildPracticeEntries() {
        practiceRow.removeAllViews();
        FingerPosition.Position[] positions = FingerPosition.POSITIONS;
        for (int p = 0; p < positions.length; p++) {
            final int positionIndex = p;
            Button b = new Button(this);
            b.setText(getString(R.string.practice_entry, positions[p].name));
            b.setTextSize(15f);
            b.setAllCaps(false);
            b.setBackgroundResource(R.drawable.bg_mode_button);
            b.setStateListAnimator(null);
            b.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, 0, 0, 0);
            b.setMinHeight(0);
            b.setMinWidth(0);
            b.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent intent = new Intent(MainActivity.this, PracticeActivity.class);
                    intent.putExtra(PracticeActivity.EXTRA_POSITION_INDEX, positionIndex);
                    startActivity(intent);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
            lp.setMargins(0, 0, dp(4), 0);
            practiceRow.addView(b, lp);
        }
    }

    /** dp 转 px。 */
    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    // ---------------- 挡位切换 ----------------

    /** 切到自动挡:拨哪根弦都认,不需要选。 */
    private void switchToAuto() {
        mode = Mode.AUTO;
        modeBtn.setText(R.string.mode_auto);
        hintText.setText(R.string.hint_auto);
        // 自动挡下四个按钮只是"提示当前听到的弦",不作为选择依据
        setNoteButtonsEnabled(false);
        resetDisplay();
        noteDisplay.setText("?");
        targetFreqText.setText("");
    }

    /** 切回手动挡:自己点按钮选弦,保留原有行为。 */
    private void switchToManual() {
        mode = Mode.MANUAL;
        modeBtn.setText(R.string.mode_manual);
        hintText.setText(R.string.hint_manual);
        setNoteButtonsEnabled(true);
        selectNote(target);
    }

    /** 手动挡下按钮可点;自动挡下作为只读提示。 */
    private void setNoteButtonsEnabled(boolean enabled) {
        for (Button b : noteButtons) {
            b.setEnabled(enabled);
            b.setAlpha(enabled ? 1.0f : 0.55f);
        }
    }

    // ---------------- 选弦 / 显示 ----------------

    private void selectNote(TunerLogic.Note note) {
        target = note;
        noteDisplay.setText(note.name);
        highlightSelectedButton(note);
        targetFreqText.setText(getString(R.string.target_freq, TunerLogic.formatHz(note.freq)));
        gauge.setCents(0f, false);
        smoother.reset();
        statusText.setText(listening ? R.string.status_listening : R.string.hint_listen);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        detectedFreqText.setText("");
        suggestText.setVisibility(View.GONE);
    }

    /** 选中的弦按钮高亮(选中=绿色,其余=深灰),用户一眼知道当前在调哪根弦。 */
    private void highlightSelectedButton(TunerLogic.Note selected) {
        for (int i = 0; i < noteButtons.length; i++) {
            boolean on = TunerLogic.NOTES[i].name.equals(selected.name);
            noteButtons[i].setBackgroundResource(
                    on ? R.drawable.bg_note_button_selected : R.drawable.bg_note_button);
        }
    }

    private void resetDisplay() {
        gauge.setCents(0f, false);
        detectedFreqText.setText("");
        suggestText.setVisibility(View.GONE);
        statusText.setText(listening ? R.string.status_listening : R.string.hint_listen);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        smoother.reset();
    }

    // ---------------- 聆听控制 ----------------

    private void startListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        if (!detector.isRunning()) {
            detector.start();
        }
        listening = true;
        startBtn.setText(R.string.btn_stop);
        statusText.setText(R.string.status_listening);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
    }

    private void stopListening() {
        detector.stop();
        listening = false;
        startBtn.setText(R.string.btn_start);
        statusText.setText(R.string.status_silent);
        detectedFreqText.setText("");
        suggestText.setVisibility(View.GONE);
        gauge.setCents(0f, false);
        levelMeter.setLevel(0, false);
        smoother.reset();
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
                    statusText.setTextColor(ContextCompat.getColor(MainActivity.this,
                            R.color.text_secondary));
                    detectedFreqText.setText("");
                    gauge.setCents(0f, false);
                    suggestText.setVisibility(View.GONE);
                    return;
                }

                detectedFreqText.setText(
                        getString(R.string.detected_freq, TunerLogic.formatHz(frequencyHz)));

                TunerLogic.Match match = TunerLogic.match(frequencyHz);
                if (mode == Mode.AUTO) {
                    applyAuto(match);
                } else {
                    applyManual(frequencyHz, match);
                }
            }
        });
    }

    /** 自动挡:直接用认出来的弦算偏差。 */
    private void applyAuto(TunerLogic.Match match) {
        target = match.note;
        noteDisplay.setText(match.note.name);
        highlightSelectedButton(match.note);
        targetFreqText.setText(getString(R.string.target_freq,
                TunerLogic.formatHz(match.note.freq)));

        double cents = smoother.push(match.cents);
        showVerdict(cents);

        if (!match.confident) {
            // 听到的音离四根弦都很远 —— 明确说"不是小提琴的弦",不硬塞给最近的那根
            suggestText.setText(R.string.not_a_violin_string);
            suggestText.setVisibility(View.VISIBLE);
        } else {
            suggestText.setVisibility(View.GONE);
        }
    }

    /**
     * 手动挡:按**用户选的弦**算偏差(不是按认出来的那根弦),
     * 同时如果听到的是别的弦,提示用户切过去。
     */
    private void applyManual(double detectedHz, TunerLogic.Match match) {
        double rawCents = TunerLogic.centsOff(detectedHz, target.freq);
        double cents = smoother.push(rawCents);
        showVerdict(cents);

        if (match.confident && !match.note.name.equals(target.name)) {
            suggestText.setText(getString(R.string.suggest_switch, match.note.name));
            suggestText.setVisibility(View.VISIBLE);
        } else {
            suggestText.setVisibility(View.GONE);
        }
    }

    /** 显示偏差结论(状态行 + 指针)。 */
    private void showVerdict(double cents) {
        TunerLogic.Verdict verdict = TunerLogic.verdict(cents);
        boolean inTune = verdict == TunerLogic.Verdict.IN_TUNE;

        gauge.setCents((float) cents, inTune);
        if (inTune) {
            statusText.setText(R.string.status_in_tune);
            statusText.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.in_tune));
        } else if (verdict == TunerLogic.Verdict.LOW) {
            statusText.setText(getString(R.string.status_low, (int) Math.round(-cents)));
            statusText.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.off_pitch));
        } else {
            statusText.setText(getString(R.string.status_high, (int) Math.round(cents)));
            statusText.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.off_pitch));
        }
    }

    /** 麦克风出错:把原因直接显示在状态栏,并且把错误详情复制到剪贴板,方便用户回报。 */
    @Override
    public void onError(final String reason) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                listening = false;
                startBtn.setText(R.string.btn_start);
                statusText.setText(reason);
                statusText.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.off_pitch));
                detectedFreqText.setText("");
                levelMeter.setLevel(0, false);
                Toast.makeText(MainActivity.this, reason, Toast.LENGTH_LONG).show();
                copyToClipboard(reason);
            }
        });
    }

    private void copyToClipboard(String text) {
        try {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("tuner-error", text));
            }
        } catch (Exception ignored) {
            // 剪贴板不可用不是致命问题
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_MIC) {
            return;
        }
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening();
        } else {
            Toast.makeText(this, R.string.perm_denied_toast, Toast.LENGTH_SHORT).show();
            statusText.setText(R.string.status_permission_denied);
            statusText.setTextColor(ContextCompat.getColor(this, R.color.off_pitch));
        }
    }

    @Override
    protected void onDestroy() {
        detector.stop();
        super.onDestroy();
    }
}
