package io.github.iamwilmar.mhriseport;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Original procedural artwork: no game assets or third-party fonts. */
final class Re6LauncherArt extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        c.save();
        c.translate(b.left, b.top);
        float w = b.width(), h = b.height();
        paint.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0xFF070910, 0xFF151B29, 0xFF200E1A, 0xFF08090F},
                new float[]{0f, .42f, .72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(new RadialGradient(w * .83f, h * .34f, Math.max(w, h) * .52f,
                new int[]{0x557D254A, 0x007D254A}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        paint.setStrokeWidth(Math.max(1f, h / 420f));
        for (int i = 0; i < 14; i++) {
            float x = w * (.53f + i * .043f);
            paint.setColor(i % 3 == 0 ? 0x368CA4C1 : 0x187A657F);
            path.reset();
            path.moveTo(x, 0);
            path.lineTo(x - w * .11f, h * .37f);
            path.lineTo(x + w * .015f, h * .62f);
            path.lineTo(x - w * .13f, h);
            paint.setStyle(Paint.Style.STROKE);
            c.drawPath(path, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xA907090F);
        c.drawRect(0, 0, w, h, paint);
        c.restore();
    }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
