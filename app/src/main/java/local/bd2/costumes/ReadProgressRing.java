package local.bd2.costumes;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Covers the idle rim while the phone is being scanned. The center icon stays in place. */
final class ReadProgressRing extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private ValueAnimator motion;
    private float start, sweep;

    ReadProgressRing(Context context) {
        super(context);
        setVisibility(GONE);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        track.setColor(0xffedeef9);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override protected void onSizeChanged(int w, int h, int oldWidth, int oldHeight) {
        float width = Math.min(w, h) * 6f / 88f;
        arc.setStrokeWidth(width);
        oval.set(width / 2, width / 2, w - width / 2, h - width / 2);
        arc.setShader(new SweepGradient(w / 2f, h / 2f,
                new int[]{0xff55c9d9, 0xff828eea, 0xffbb90ea, 0xffeda7cd, 0xff55c9d9}, null));
    }

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) / 2f, track);
        canvas.rotate(start - 90f, getWidth() / 2f, getHeight() / 2f);
        canvas.drawArc(oval, 0f, sweep, false, arc);
    }

    void showStep(int done, int total) {
        stopMotion();
        setVisibility(VISIBLE);
        start = 0;
        if (total <= 0) {
            sweep = 105f;
            if (ValueAnimator.areAnimatorsEnabled()) {
                motion = ValueAnimator.ofFloat(0f, 360f);
                motion.setDuration(950);
                motion.setRepeatCount(ValueAnimator.INFINITE);
                motion.setInterpolator(new LinearInterpolator());
                motion.addUpdateListener(a -> {
                    start = (float) a.getAnimatedValue();
                    invalidate();
                });
                motion.start();
            }
        } else {
            float target = Math.min(360f, Math.max(0, done) * 360f / total);
            if (target > sweep && done < total && ValueAnimator.areAnimatorsEnabled()) {
                motion = ValueAnimator.ofFloat(sweep, target);
                motion.setDuration(80);
                motion.setInterpolator(new LinearInterpolator());
                motion.addUpdateListener(a -> {
                    sweep = (float) a.getAnimatedValue();
                    invalidate();
                });
                motion.start();
            } else sweep = target;
        }
        invalidate();
    }

    private void stopMotion() {
        if (motion != null) motion.cancel();
        motion = null;
    }

    void reset() {
        stopMotion();
        start = sweep = 0;
        setVisibility(GONE);
    }

    @Override protected void onDetachedFromWindow() {
        stopMotion();
        super.onDetachedFromWindow();
    }
}
