package local.bd2.costumes;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

final class AppBackdrop extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader blue, rose, violet;
    private int alpha = 255;

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        float width = bounds.width();
        float height = bounds.height();
        if (width <= 0 || height <= 0) return;
        blue = glow(bounds.left, bounds.top + height * .10f, Math.max(width, height * .55f), 0xffbfe8ee);
        rose = glow(bounds.right, bounds.top + height * .24f, Math.max(width * .84f, height * .48f), 0xfff7e2eb);
        violet = glow(bounds.left + width * .77f, bounds.bottom, Math.max(width, height * .52f), 0xffdbcaf5);
    }

    private static Shader glow(float x, float y, float radius, int color) {
        return new RadialGradient(x, y, radius, color, color & 0x00ffffff, Shader.TileMode.CLAMP);
    }

    @Override public void draw(Canvas canvas) {
        paint.setShader(null);
        paint.setColor(0xfff1f7fb);
        paint.setAlpha(alpha);
        canvas.drawRect(getBounds(), paint);
        paint.setShader(blue);
        canvas.drawRect(getBounds(), paint);
        paint.setShader(rose);
        canvas.drawRect(getBounds(), paint);
        paint.setShader(violet);
        canvas.drawRect(getBounds(), paint);
        paint.setShader(null);
    }

    @Override public void setAlpha(int value) { alpha = value; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @SuppressWarnings("deprecation")
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
