package app.violintuner;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

/**
 * 麦克风实时测音高(YIN / 归一化自相关)。
 *
 * 只负责"听到什么频率",不关心准不准 —— 判断逻辑在 {@link TunerLogic}。
 */
public final class PitchDetector {

    public interface Listener {
        /** 检测到基频(Hz)。silence=true 表示只有噪音,没听到音高。 */
        void onPitch(double frequencyHz, double rms, boolean silence);
    }

    private static final int SAMPLE_RATE = 44100;
    private static final int FRAME = 2048;
    /** 最高可识别频率 ~1100Hz,最低 ~71Hz(G3 是 196Hz,余量充足)。 */
    private static final int MIN_LAG = 40;
    private static final int MAX_LAG = 620;
    /** YIN 绝对阈值,越小越严格。 */
    private static final float THRESHOLD = 0.15f;
    /** 静音门限(PCM16 幅度),低于此值当作没拨弦。 */
    private static final double SILENCE_RMS = 700.0;

    private final Listener listener;

    private volatile boolean running;
    private Thread thread;

    public PitchDetector(Listener listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this::loop, "pitch-detector");
        thread.start();
    }

    public void stop() {
        running = false;
        Thread t = thread;
        thread = null;
        if (t != null) {
            t.interrupt();
        }
    }

    private void loop() {
        int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (minBuf <= 0) {
            minBuf = FRAME * 4;
        }
        int bufSize = Math.max(minBuf, FRAME * 4);

        AudioRecord record = null;
        try {
            record = new AudioRecord(MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize);
            if (record.getState() != AudioRecord.STATE_INITIALIZED) {
                return;
            }
            record.startRecording();

            short[] raw = new short[FRAME * 2];
            float[] frame = new float[FRAME];
            float[] diff = new float[MAX_LAG + 1];
            int have = 0;

            while (running) {
                int n = record.read(raw, have, raw.length - have);
                if (n <= 0) {
                    continue;
                }
                have += n;

                int offset = 0;
                while (have - offset >= FRAME) {
                    for (int i = 0; i < FRAME; i++) {
                        frame[i] = raw[offset + i] / 32768f;
                    }
                    offset += FRAME;

                    double rms = rms(frame);
                    if (rms < SILENCE_RMS) {
                        listener.onPitch(0, rms, true);
                    } else {
                        double freq = estimate(frame, diff);
                        listener.onPitch(freq, rms, freq <= 0);
                    }
                }
                if (offset > 0) {
                    System.arraycopy(raw, offset, raw, 0, have - offset);
                    have -= offset;
                }
            }
        } catch (Exception ignored) {
            // 权限被撤销 / 设备占用,静默停止。
        } finally {
            if (record != null) {
                try {
                    if (record.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                        record.stop();
                    }
                } catch (Exception ignored) {
                    // ignore
                }
                record.release();
            }
        }
    }

    private static double rms(float[] x) {
        double sum = 0;
        for (float v : x) {
            sum += (double) v * v;
        }
        return Math.sqrt(sum / x.length);
    }

    /** YIN:差分函数 → 归一化 → 绝对阈值取谷 → 抛物线插值。 */
    private static double estimate(float[] x, float[] diff) {
        for (int tau = 1; tau <= MAX_LAG; tau++) {
            double sum = 0;
            int limit = FRAME - tau;
            for (int j = 0; j < limit; j++) {
                double d = x[j] - x[j + tau];
                sum += d * d;
            }
            diff[tau] = (float) sum;
        }

        diff[0] = 1f;
        double running = 0;
        for (int tau = 1; tau <= MAX_LAG; tau++) {
            running += diff[tau];
            diff[tau] = (float) (diff[tau] * tau / running);
        }

        int tauEstimate = -1;
        for (int tau = 2; tau < MAX_LAG; tau++) {
            if (diff[tau] < THRESHOLD) {
                while (tau + 1 < MAX_LAG && diff[tau + 1] < diff[tau]) {
                    tau++;
                }
                tauEstimate = tau;
                break;
            }
        }
        if (tauEstimate < 0) {
            float min = Float.MAX_VALUE;
            int minIndex = -1;
            for (int tau = 2; tau < MAX_LAG; tau++) {
                if (diff[tau] < min) {
                    min = diff[tau];
                    minIndex = tau;
                }
            }
            if (minIndex < 0 || min > 0.6f) {
                return -1;
            }
            tauEstimate = minIndex;
        }

        double betterTau = tauEstimate;
        int left = Math.max(1, tauEstimate - 1);
        int right = Math.min(MAX_LAG, tauEstimate + 1);
        if (left != tauEstimate && right != tauEstimate) {
            double s0 = diff[left];
            double s1 = diff[tauEstimate];
            double s2 = diff[right];
            double denom = 2 * (2 * s1 - s2 - s0);
            if (denom != 0) {
                betterTau = tauEstimate + (s2 - s0) / denom;
            }
        }

        if (betterTau < MIN_LAG) {
            return -1;
        }
        return SAMPLE_RATE / betterTau;
    }
}
