package app.violintuner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/**
 * 指针式音分表:-50(偏低) → 0(准) → +50(偏高)。
 */
public class TunerGaugeView extends View {

    private static final float MAX_CENTS = 50f;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint zonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint needlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tickPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float cents;
    private boolean inTune;

    public TunerGaugeView(Context context) {
        this(context, null);
    }

    public TunerGaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        trackPaint.setColor(Color.parseColor("#E0E0E0"));
        zonePaint.setColor(Color.parseColor("#2E7D32"));
        needlePaint.setColor(Color.parseColor("#37474F"));
        tickPaint.setColor(Color.parseColor("#9E9E9E"));
        tickPaint.setStrokeWidth(3f);
        tickPaint.setStrokeCap(Paint.Cap.ROUND);
        labelPaint.setColor(Color.parseColor("#757575"));
        labelPaint.setTextSize(26f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    /** 设置当前偏差(音分)与是否已调准。 */
    public void setCents(float cents, boolean inTune) {
        this.cents = Math.max(-MAX_CENTS, Math.min(MAX_CENTS, cents));
        this.inTune = inTune;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        // 按控件实际尺寸缩放,这样表盘放到任何高度都不会变形/留白。
        // 设计尺寸用 dp(参考 460dp x 118dp),实际控件更小时等比缩小 ——
        // 保证不同屏幕密度、不同表盘高度下,比例都一样。
        float scale = Math.min(w / dp(460f), h / dp(118f));
        float left = dp(40f) * scale;
        float right = w - dp(40f) * scale;
        float midY = h / 2 - dp(10f) * scale;
        float trackH = dp(18f) * scale;

        RectF track = new RectF(left, midY - trackH / 2, right, midY + trackH / 2);
        canvas.drawRoundRect(track, trackH / 2, trackH / 2, trackPaint);

        // 中间"已调准"的绿色区间
        float zoneHalf = (right - left) * TunerLogic.IN_TUNE_CENTS / (2 * MAX_CENTS);
        RectF zone = new RectF((left + right) / 2 - zoneHalf, midY - trackH / 2,
                (left + right) / 2 + zoneHalf, midY + trackH / 2);
        canvas.drawRoundRect(zone, trackH / 2, trackH / 2, zonePaint);

        // 刻度
        for (int c = -50; c <= 50; c += 25) {
            float x = left + (right - left) * (c + MAX_CENTS) / (2 * MAX_CENTS);
            float tickH = (c == 0) ? dp(26f) * scale : dp(16f) * scale;
            canvas.drawLine(x, midY + trackH / 2 + dp(8f) * scale,
                    x, midY + trackH / 2 + dp(8f) * scale + tickH, tickPaint);
        }
        labelPaint.setTextSize(dp(13f));
        float labelY = midY + trackH / 2 + dp(26f);
        canvas.drawText("偏低", left + dp(28f), labelY, labelPaint);
        canvas.drawText("偏高", right - dp(28f), labelY, labelPaint);
        canvas.drawText("准", (left + right) / 2, labelY, labelPaint);

        // 指针
        float nx = left + (right - left) * (cents + MAX_CENTS) / (2 * MAX_CENTS);
        needlePaint.setColor(inTune ? Color.parseColor("#2E7D32") : Color.parseColor("#EF6C00"));
        canvas.drawRoundRect(new RectF(nx - dp(5f) * scale, midY - trackH,
                nx + dp(5f) * scale, midY + trackH),
                dp(5f) * scale, dp(5f) * scale, needlePaint);
    }

    /** dp 转 px。 */
    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }
}
