package app.violintuner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * 手指手型示意图:画出 4 个手指,标出哪两个靠在一起。
 *
 * 这是"手型"的直观形态 —— 手指之间的距离关系。
 * 靠在一起的那两个指头会画得更近,并高亮成绿色。
 */
public class FingerShapeView extends View {

    private final Paint fingerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** 1~4 指相对空弦的半音数。 */
    private int[] fingerSemitones = {0, 0, 0, 0};
    /** 靠近的那对指头里靠前的那个(1~4);-1 = 没有靠近的。 */
    private int closeIndex = -1;
    /** 空弦相对 1 指的半音数(1 指通常在空弦上方,故为负)。 */
    private int openSemitones = 0;

    private static final int CLOSE_COLOR = 0xFF2E7D32;
    private static final int NORMAL_COLOR = 0xFF9E9E9E;
    private static final int LABEL_COLOR = 0xFF616161;

    public FingerShapeView(Context context) {
        super(context);
        init();
    }

    public FingerShapeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        fingerPaint.setStyle(Paint.Style.STROKE);
        fingerPaint.setStrokeWidth(dp(4));
        fingerPaint.setStrokeCap(Paint.Cap.ROUND);

        labelPaint.setTextSize(dp(10));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setColor(LABEL_COLOR);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    /**
     * 设置手型。
     *
     * @param semitones 4 个手指相对空弦的半音数(4 个值,对应 1~4 指)
     * @param closeIndex 靠近的那对指头里靠前的那个(1~4);-1 = 没有
     */
    public void setShape(int[] semitones, int closeIndex) {
        if (semitones == null || semitones.length != 4) {
            return;
        }
        this.fingerSemitones = semitones;
        this.closeIndex = closeIndex;
        // 空弦画在 1 指下方:1 指相对空弦的偏移为负
        this.openSemitones = semitones[0] - 2;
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

        // 横向:按音高差分摊,靠得近的两个指头自然画得近
        // 纵向:音高 -> y
        float padTop = dp(10);
        float padBottom = dp(12);
        float usable = h - padTop - padBottom;

        int minSemi = Integer.MAX_VALUE;
        int maxSemi = Integer.MIN_VALUE;
        for (int v : fingerSemitones) {
            minSemi = Math.min(minSemi, v);
            maxSemi = Math.max(maxSemi, v);
        }
        minSemi = Math.min(minSemi, openSemitones);
        int span = Math.max(maxSemi - minSemi, 1);

        // 音高 -> x(横向位置也反映音高差,这样"靠"看起来更直观)
        float usableW = w - dp(24);
        float[] xs = new float[4];
        for (int i = 0; i < 4; i++) {
            float ratio = (float) (fingerSemitones[i] - minSemi) / span;
            xs[i] = dp(12) + ratio * usableW;
        }

        // 空弦线
        float openY = h - padBottom - 4;
        fingerPaint.setColor(0xFFBDBDBD);
        fingerPaint.setStrokeWidth(dp(1.5f));
        canvas.drawLine(dp(4), openY, w - dp(4), openY, fingerPaint);

        fingerPaint.setStrokeWidth(dp(3.5f));
        for (int i = 0; i < 4; i++) {
            float x = xs[i];
            // 音高越高,指头越高
            float ratio = (float) (fingerSemitones[i] - minSemi) / span;
            float y = h - padBottom - 4 - ratio * (usable - dp(6));

            boolean isClose = (closeIndex == i + 1) || (closeIndex == i);
            fingerPaint.setColor(isClose ? CLOSE_COLOR : NORMAL_COLOR);

            // 手指:从弦往上
            canvas.drawLine(x, openY, x, y, fingerPaint);
            // 指头
            canvas.drawCircle(x, y, dp(4.5f), fingerPaint);

            canvas.drawText(String.valueOf(i + 1), x, h - dp(1), labelPaint);
        }
    }
}
