package tv.notch.nowplaying;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Three rounded bars that bounce out of phase while music plays. Animates only while running. */
final class EqualizerView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF bar = new RectF();
    private final float density;
    private ValueAnimator anim;
    private float phase;

    EqualizerView(Context c, int color) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        paint.setColor(color);
    }

    void setRunning(boolean run) {
        if (run && anim == null) {
            anim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2));
            anim.setDuration(1100);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> { phase = (float) a.getAnimatedValue(); invalidate(); });
            anim.start();
        } else if (!run && anim != null) {
            anim.cancel();
            anim = null;
            phase = 0f;
            invalidate();
        }
    }

    @Override protected void onDetachedFromWindow() { setRunning(false); super.onDetachedFromWindow(); }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        float bw = 3.5f * density, gap = 3f * density, r = bw / 2f;
        float total = bw * 3 + gap * 2, x = (w - total) / 2f;
        float[] offs = {0f, 2.1f, 4.2f};
        for (int i = 0; i < 3; i++) {
            float level = anim == null ? 0.35f
                    : 0.3f + 0.7f * (0.5f + 0.5f * (float) Math.sin(phase * (i == 1 ? 2 : 1) + offs[i]));
            float bh = Math.max(bw, h * level);
            bar.set(x, (h - bh) / 2f, x + bw, (h + bh) / 2f);
            canvas.drawRoundRect(bar, r, r, paint);
            x += bw + gap;
        }
    }
}
