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

/** Original biohazard operations artwork, generated once per size. No game assets, bitmaps or animation. */
final class Re6LauncherArt extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Shader base, cold, alarm, vignette;
    private final Path grid = new Path(), circuit = new Path(), traces = new Path(), hazard = new Path();
    private float cx, cy, radius;
    private int alpha = 255;

    @Override protected void onBoundsChange(Rect b) {
        super.onBoundsChange(b);
        float w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        base = new LinearGradient(0, 0, w, h,
                new int[]{0xFF070D13, 0xFF132A36, 0xFF0A1821, 0xFF100C13},
                new float[]{0f, .37f, .72f, 1f}, Shader.TileMode.CLAMP);
        cold = new RadialGradient(w * .73f, h * .42f, Math.max(w, h) * .52f,
                new int[]{0x70518596, 0x00518596}, null, Shader.TileMode.CLAMP);
        alarm = new RadialGradient(w * .05f, h * .74f, Math.max(w, h) * .38f,
                new int[]{0x755C1927, 0x005C1927}, null, Shader.TileMode.CLAMP);
        vignette = new RadialGradient(w * .50f, h * .50f, Math.max(w, h) * .62f,
                new int[]{0x00000000, 0xB6000308}, null, Shader.TileMode.CLAMP);
        grid.reset();
        float step = Math.max(12f, h / 19f);
        for (float x = 0; x < w; x += step) { grid.moveTo(x, 0); grid.lineTo(x, h); }
        for (float y = 0; y < h; y += step) { grid.moveTo(0, y); grid.lineTo(w, y); }
        traces.reset();
        for (int i = 0; i < 12; i++) {
            float y = h * (.12f + i * .071f);
            traces.moveTo(0, y);
            traces.lineTo(w * .10f, y);
            traces.lineTo(w * .15f, y - h * .035f);
            traces.lineTo(w * .28f, y - h * .035f);
        }
        circuit.reset();
        for (int i = 0; i < 6; i++) {
            float x = w * (.69f + i * .065f);
            circuit.moveTo(x, 0);
            circuit.lineTo(x - w * .08f, h * .27f);
            circuit.lineTo(x - w * .02f, h * .50f);
            circuit.lineTo(x - w * .12f, h);
        }
        cx = w * .79f; cy = h * .51f; radius = h * .38f;
        // Three interlocking containment lobes: a faint, original warning emblem in the scanner.
        hazard.reset();
        for (int i = 0; i < 3; i++) {
            double angle = Math.toRadians(-90 + i * 120);
            float x = cx + (float)Math.cos(angle) * radius * .36f;
            float y = cy + (float)Math.sin(angle) * radius * .36f;
            hazard.addCircle(x, y, radius * .32f, Path.Direction.CW);
        }
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        if (b.isEmpty() || base == null) return;
        c.save();
        c.translate(b.left, b.top);
        float w = b.width(), h = b.height();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(alpha);
        paint.setShader(base); c.drawRect(0, 0, w, h, paint);
        paint.setShader(cold); c.drawRect(0, 0, w, h, paint);
        paint.setShader(alarm); c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, h / 600f));
        paint.setColor(0x196DB4C8); c.drawPath(grid, paint);
        paint.setColor(0x386FAFC1); c.drawPath(circuit, paint);
        paint.setColor(0x397C494F); c.drawPath(traces, paint);
        paint.setColor(0x486AA7B8);
        c.drawCircle(cx, cy, radius, paint);
        c.drawCircle(cx, cy, radius * .76f, paint);
        c.drawCircle(cx, cy, radius * .15f, paint);
        c.drawArc(cx - radius * 1.08f, cy - radius * 1.08f, cx + radius * 1.08f, cy + radius * 1.08f,
                -72, 138, false, paint);
        paint.setStrokeWidth(Math.max(2f, h / 140f));
        paint.setColor(0x397DB7C2); c.drawPath(hazard, paint);
        paint.setColor(0x75BA5158);
        c.drawArc(cx - radius, cy - radius, cx + radius, cy + radius, 135, 66, false, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setAlpha(alpha);
        paint.setShader(vignette); c.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        c.restore();
    }

    static Drawable plate(int fill, int edge, int accent, float stroke, float cut) {
        return new TacticalPlate(fill, edge, accent, stroke, cut);
    }

    private static final class TacticalPlate extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path shape = new Path(), marks = new Path();
        private final int fill, edge, accent;
        private final float stroke, cut;
        private int opacity = 255;

        TacticalPlate(int fill, int edge, int accent, float stroke, float cut) {
            this.fill = fill; this.edge = edge; this.accent = accent;
            this.stroke = stroke; this.cut = cut;
        }

        @Override protected void onBoundsChange(Rect b) {
            float l = b.left + stroke, t = b.top + stroke, r = b.right - stroke, bot = b.bottom - stroke;
            float k = Math.max(0, Math.min(cut, Math.min(r-l, bot-t) * .25f));
            shape.reset();
            shape.moveTo(l + k, t); shape.lineTo(r, t); shape.lineTo(r, bot-k);
            shape.lineTo(r-k, bot); shape.lineTo(l, bot); shape.lineTo(l, t+k); shape.close();
            marks.reset();
            marks.moveTo(l+k, t); marks.lineTo(Math.min(r, l+k+cut*2), t);
            marks.moveTo(r-k, bot); marks.lineTo(Math.max(l, r-k-cut*2), bot);
        }

        private void color(int value) {
            p.setColor(value);
            p.setAlpha((value >>> 24) * opacity / 255);
        }
        @Override public void draw(Canvas c) {
            p.setStyle(Paint.Style.FILL); color(fill); c.drawPath(shape, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(stroke); color(edge); c.drawPath(shape, p);
            p.setStrokeWidth(stroke * 2); color(accent); c.drawPath(marks, p);
        }
        @Override public void setAlpha(int a) { opacity = a; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    @Override public void setAlpha(int a) { alpha = a; invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter f) { paint.setColorFilter(f); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
