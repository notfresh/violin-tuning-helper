package app.violintuner;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * 主界面:选弦 → 听音高 → 显示准不准。
 */
public class MainActivity extends AppCompatActivity implements PitchDetector.Listener {

    private static final int REQ_MIC = 1001;

    private TextView noteDisplay;
    private TextView targetFreqText;
    private TextView statusText;
    private TextView detectedFreqText;
    private TextView suggestText;
    private TunerGaugeView gauge;
    private Button startBtn;
    private Button[] noteButtons;

    private PitchDetector detector;
    private TunerLogic.Note target = TunerLogic.NOTES[0];
    private boolean listening;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        noteDisplay = findViewById(R.id.note_display);
        targetFreqText = findViewById(R.id.target_freq);
        statusText = findViewById(R.id.status);
        detectedFreqText = findViewById(R.id.detected_freq);
        suggestText = findViewById(R.id.suggest);
        gauge = findViewById(R.id.gauge);
        startBtn = findViewById(R.id.btn_start);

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

        detector = new PitchDetector(this);

        TextView version = findViewById(R.id.version);
        version.setText("版本 " + BuildConfig.VERSION_NAME);

        selectNote(TunerLogic.NOTES[0]);
    }

    private void selectNote(TunerLogic.Note note) {
        target = note;
        noteDisplay.setText(note.name);
        highlightSelectedButton(note);
        targetFreqText.setText(getString(R.string.target_freq, TunerLogic.formatHz(note.freq)));
        gauge.setCents(0f, false);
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
        startBtn.setText("停止聆听");
        statusText.setText(R.string.status_listening);
        statusText.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
    }

    private void stopListening() {
        detector.stop();
        listening = false;
        startBtn.setText("开始聆听");
        statusText.setText(R.string.status_silent);
        detectedFreqText.setText("");
        suggestText.setVisibility(View.GONE);
        gauge.setCents(0f, false);
    }

    @Override
    public void onPitch(double frequencyHz, double rms, boolean silence) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!listening) {
                    return;
                }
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

                double cents = TunerLogic.centsOff(frequencyHz, target.freq);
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

                // 听错了弦:偏差极大时提示切到正确的弦
                TunerLogic.Note nearest = TunerLogic.nearestNote(frequencyHz);
                if (nearest != null && !nearest.name.equals(target.name)
                        && Math.abs(cents) > TunerLogic.SWITCH_SUGGEST_CENTS) {
                    suggestText.setText(getString(R.string.suggest_switch, nearest.name));
                    suggestText.setVisibility(View.VISIBLE);
                } else {
                    suggestText.setVisibility(View.GONE);
                }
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
            startListening();
        } else {
            Toast.makeText(this, R.string.perm_denied_toast, Toast.LENGTH_SHORT).show();
            statusText.setText(R.string.status_permission_denied);
        }
    }

    @Override
    protected void onDestroy() {
        detector.stop();
        super.onDestroy();
    }
}
