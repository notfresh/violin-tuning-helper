package app.violintuner;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.util.Arrays;

/**
 * 麦克风实时测音高(YIN / 归一化自相关)。
 *
 * 只负责"听到什么频率"和"录到多少音量",不关心准不准 —— 判断逻辑在 {@link TunerLogic}。
 *
 * 所有失败路径都会回调 {@link Listener#onError},不静默吞异常:否则用户只能看到
 * "没反应",无从判断是麦克风没开、被占用,还是音量太低。
 */
public final class PitchDetector {

    public interface Listener {
        /** 检测到基频(Hz)。silence=true 表示只有噪音,没听到音高。 */
        void onPitch(double frequencyHz, double rms, boolean silence);

        /** 出错了,reason 已经是可直接显示给人看的中文。 */
        void onError(String reason);
    }

    /** 采样率候选,按优先级降级 —— 部分设备不支持 44100。 */
    private static final int[] SAMPLE_RATES = {44100, 22050, 16000};
    private static final int FRAME = 2048;
    /** 最低识别频率约 71Hz(G3 是 196Hz,余量充足)。 */
    private static final double MIN_FREQ = 71.0;
    /** 最高识别频率约 1100Hz。 */
    private static final double MAX_FREQ = 1100.0;
    /** YIN 绝对阈值,越小越严格。 */
    private static final float THRESHOLD = 0.15f;
    /**
     * 静音门限 —— 注意这是**归一化**后的 RMS(frame 取值范围 ±1),
     * 所以门限必须是小数。写成 700 这种整数会让所有帧都被判成静音(历史 bug)。
     */
    private static final double SILENCE_RMS = 0.008;

    private final Listener listener;

    private volatile boolean running;
    private volatile int sampleRate;
    private volatile AudioRecord record;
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
        // 主动停录音,让阻塞中的 read() 立刻返回,否则线程要等下一个音频帧才醒。
        AudioRecord r = record;
        if (r != null) {
            try {
                r.stop();
            } catch (Exception ignored) {
                // ignore
            }
        }
        Thread t = thread;
        thread = null;
        if (t != null) {
            t.interrupt();
        }
    }

    private void loop() {
        AudioRecord rec = null;
        try {
            rec = openRecord();
            if (rec == null) {
                return;
            }
            record = rec;
            rec.startRecording();

            if (rec.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                listener.onError("麦克风启动失败,请退出其他占用麦克风的 App 后重试");
                return;
            }

            int sr = sampleRate;
            int minLag = Math.max(2, (int) (sr / MAX_FREQ));
            int maxLag = Math.min((int) (sr / MIN_FREQ), FRAME / 2);
            short[] raw = new short[FRAME * 2];
            float[] frame = new float[FRAME];
            float[] diff = new float[maxLag + 1];
            int have = 0;

            while (running) {
                int n = rec.read(raw, have, raw.length - have);
                if (n == AudioRecord.ERROR_INVALID_OPERATION
                        || n == AudioRecord.ERROR_BAD_VALUE
                        || n == AudioRecord.ERROR_DEAD_OBJECT) {
                    listener.onError("麦克风读取出错(错误码 " + n + "),请重试");
                    return;
                }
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
                        double freq = estimate(frame, diff, sr, minLag, maxLag);
                        listener.onPitch(freq, rms, freq <= 0);
                    }
                }
                if (offset > 0) {
                    System.arraycopy(raw, offset, raw, 0, have - offset);
                    have -= offset;
                }
            }
        } catch (SecurityException e) {
            listener.onError("没有麦克风权限,请到系统设置里给本 App 授予麦克风权限");
        } catch (IllegalStateException e) {
            listener.onError("麦克风被其他 App 占用,请关闭录音类 App 后重试");
        } catch (IllegalArgumentException e) {
            listener.onError("当前设备不支持该采样率,无法开始聆听");
        } catch (Exception e) {
            listener.onError("聆听出错:" + e.getClass().getSimpleName() + " " + e.getMessage());
        } finally {
            record = null;
            if (rec != null) {
                try {
                    if (rec.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                        rec.stop();
                    }
                } catch (Exception ignored) {
                    // ignore
                }
                rec.release();
            }
        }
    }

    /** 依次尝试支持的采样率,都失败返回 null。 */
    private AudioRecord openRecord() {
        for (int sr : SAMPLE_RATES) {
            int minBuf = AudioRecord.getMinBufferSize(sr,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            int bufSize = minBuf > 0 ? Math.max(minBuf, FRAME * 4) : FRAME * 4;
            try {
                AudioRecord r = new AudioRecord(MediaRecorder.AudioSource.MIC, sr,
                        AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, bufSize);
                if (r.getState() == AudioRecord.STATE_INITIALIZED) {
                    this.sampleRate = sr;
                    return r;
                }
                r.release();
            } catch (Exception ignored) {
                // 试下一个采样率
            }
        }
        listener.onError("无法打开麦克风,请检查是否有其他 App 正在录音");
        return null;
    }

    private static double rms(float[] x) {
        double sum = 0;
        for (float v : x) {
            sum += (double) v * v;
        }
        return Math.sqrt(sum / x.length);
    }

    /** YIN:差分函数 → 归一化 → 绝对阈值取谷 → 抛物线插值。 */
    private static double estimate(float[] x, float[] diff, int sr, int minLag, int maxLag) {
        for (int tau = 1; tau <= maxLag; tau++) {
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
        for (int tau = 1; tau <= maxLag; tau++) {
            running += diff[tau];
            diff[tau] = (float) (diff[tau] * tau / running);
        }

        int tauEstimate = -1;
        for (int tau = 2; tau < maxLag; tau++) {
            if (diff[tau] < THRESHOLD) {
                while (tau + 1 < maxLag && diff[tau + 1] < diff[tau]) {
                    tau++;
                }
                tauEstimate = tau;
                break;
            }
        }
        if (tauEstimate < 0) {
            float min = Float.MAX_VALUE;
            int minIndex = -1;
            for (int tau = 2; tau < maxLag; tau++) {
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
        int right = Math.min(maxLag, tauEstimate + 1);
        if (left != tauEstimate && right != tauEstimate) {
            double s0 = diff[left];
            double s1 = diff[tauEstimate];
            double s2 = diff[right];
            double denom = 2 * (2 * s1 - s2 - s0);
            if (denom != 0) {
                betterTau = tauEstimate + (s2 - s0) / denom;
            }
        }

        if (betterTau < minLag) {
            return -1;
        }
        return sr / betterTau;
    }

    /** 把 RMS 映射到 0~1 的电平(对数刻度),供界面画电平条。 */
    public static double levelPercent(double rms) {
        if (rms <= 0) {
            return 0;
        }
        double db = 20 * Math.log10(rms);
        // -60dB ~ 0dB
        double p = (db + 60) / 60;
        return Math.max(0, Math.min(1, p));
    }

    /** 最近 N 个读数的滑动中值,抑制指针抖动。 */
    public static final class Smoother {
        private final int size;
        private final double[] buf;
        private int idx;
        private int count;

        public Smoother(int size) {
            this.size = size;
            this.buf = new double[size];
        }

        public double push(double v) {
            buf[idx] = v;
            idx = (idx + 1) % size;
            if (count < size) {
                count++;
            }
            double[] copy = Arrays.copyOf(buf, count);
            Arrays.sort(copy);
            return copy[count / 2];
        }

        public void reset() {
            idx = 0;
            count = 0;
            Arrays.fill(buf, 0);
        }
    }
}
