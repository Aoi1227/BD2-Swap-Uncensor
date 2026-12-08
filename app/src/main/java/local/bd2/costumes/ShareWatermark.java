package local.bd2.costumes;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

final class ShareWatermark extends Drawable {
    private final String sharing;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private int alpha = 255;

    ShareWatermark(float density, String sharing) {
        this.density = density;
        this.sharing = sharing;
        paint.setColor(0xff8170aa);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        int columns = Math.max(1, (int)(bounds.width() / (210 * density)));
        float columnWidth = (float)bounds.width() / columns;
        int layer = canvas.save();
        canvas.clipRect(bounds);
        int row = 0;
        for (float y = bounds.top + 38 * density; y < bounds.bottom + 36 * density; y += 108 * density) {
            float shift = ((row++ & 1) == 0 ? -.13f : .13f) * columnWidth;
            for (int column = 0; column < columns; column++) {
                float x = bounds.left + (column + .5f) * columnWidth + shift;
                int tile = canvas.save();
                canvas.rotate(-16, x, y);
                paint.setAlpha(33 * alpha / 255);
                paint.setTextSize(30 * density);
                canvas.drawText(sharing, x, y, paint);
                canvas.restoreToCount(tile);
            }
        }
        canvas.restoreToCount(layer);
    }

    @Override public void setAlpha(int value) { alpha = value; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @SuppressWarnings("deprecation")
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
