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
    private Shader base, glow;
    private final Path[] lines = new Path[14];

    @Override protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        float w = bounds.width(), h = bounds.height();
        if (w <= 0 || h <= 0) return;
        base = new LinearGradient(0, 0, w, h,
                new int[]{0xFF09090B, 0xFF19171A, 0xFF30171D, 0xFF09090B},
                new float[]{0f, .42f, .72f, 1f}, Shader.TileMode.CLAMP);
        glow = new RadialGradient(w * .83f, h * .34f, Math.max(w, h) * .52f,
                new int[]{0x779B3039, 0x009B3039}, null, Shader.TileMode.CLAMP);
        for (int i = 0; i < lines.length; i++) {
            float x = w * (.53f + i * .043f);
            Path p = new Path();
            p.moveTo(x, 0);
            p.lineTo(x - w * .11f, h * .37f);
            p.lineTo(x + w * .015f, h * .62f);
            p.lineTo(x - w * .13f, h);
            lines[i] = p;
        }
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty() || base == null || glow == null) return;
        c.save();
        c.translate(b.left, b.top);
        float w = b.width(), h = b.height();
        paint.setColor(0xFFFFFFFF);
        paint.setShader(base);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(glow);
        c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        paint.setStrokeWidth(Math.max(1f, h / 420f));
        paint.setStyle(Paint.Style.STROKE);
        for (int i = 0; i < lines.length; i++) {
            paint.setColor(i % 3 == 0 ? 0x30C4B7AD : 0x267A4B4E);
            c.drawPath(lines[i], paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x6509090B);
        c.drawRect(0, 0, w, h, paint);
        c.restore();
    }
    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
