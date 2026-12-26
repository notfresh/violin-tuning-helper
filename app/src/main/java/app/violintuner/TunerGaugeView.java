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
        float left = 40f;
        float right = w - 40f;
        float midY = h / 2 - 10f;
        float trackH = 18f;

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
            float tickH = (c == 0) ? 26f : 16f;
            canvas.drawLine(x, midY + trackH / 2 + 8f, x, midY + trackH / 2 + 8f + tickH, tickPaint);
        }
        canvas.drawText("偏低", left + 30f, midY + trackH / 2 + 60f, labelPaint);
        canvas.drawText("偏高", right - 30f, midY + trackH / 2 + 60f, labelPaint);
        canvas.drawText("准", (left + right) / 2, midY + trackH / 2 + 60f, labelPaint);

        // 指针
        float nx = left + (right - left) * (cents + MAX_CENTS) / (2 * MAX_CENTS);
        needlePaint.setColor(inTune ? Color.parseColor("#2E7D32") : Color.parseColor("#EF6C00"));
        canvas.drawRoundRect(new RectF(nx - 5f, midY - trackH, nx + 5f, midY + trackH),
                5f, 5f, needlePaint);
    }
}
