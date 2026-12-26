package app.violintuner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

/**
 * 麦克风电平条 —— 用来区分"没拾到弦声"和"程序卡住了"。
 * 绿色的段代表"录到了足够响的声音",可以直接判定麦克风工作正常。
 */
public class LevelMeterView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private double level;      // 0~1
    private boolean audible;   // 是否超过"能识别音高"的门槛

    public LevelMeterView(Context context) {
        this(context, null);
    }

    public LevelMeterView(Context context, AttributeSet attrs) {
        super(context, attrs);
        trackPaint.setColor(Color.parseColor("#E0E0E0"));
        fillPaint.setColor(Color.parseColor("#9E9E9E"));
    }

    public void setLevel(double level, boolean audible) {
        this.level = Math.max(0, Math.min(1, level));
        this.audible = audible;
        fillPaint.setColor(audible ? Color.parseColor("#2E7D32") : Color.parseColor("#EF6C00"));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float r = h / 2;

        canvas.drawRoundRect(0, 0, w, h, r, r, trackPaint);
        if (level > 0) {
            canvas.drawRoundRect(0, 0, Math.max(h, w * (float) level), h, r, r, fillPaint);
        }
    }
}
