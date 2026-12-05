package io.github.iamwilmar.mhriseport;

import android.content.Context;
import android.animation.ValueAnimator;
import android.os.SystemClock;
import java.io.InputStream;
import java.io.IOException;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.View;
import java.util.Random;

/** Original static cellular artwork inspired by the RE6 main menu. */
final class Re6LauncherArt extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path[] cells = new Path[42];
    private final Shader[] membranes = new Shader[42];
    private final Path fibres = new Path();
    private Shader base, blue, violet, vignette;
    private float unit;
    private final Bitmap city;
    private final boolean animatedCells;
    private Shader cellGlow;
    private Shader mist;
    private final RectF cityRect = new RectF();
    private Shader fog;
    private final float[] px = new float[44], py = new float[44], speed = new float[44];
    private boolean running;
    private View root, emblem, primary;
    private long start;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running || getCallback() == null) return;
            invalidateSelf();
            if (root != null) { View focus = root.findFocus(); if (focus != null) focus.invalidate(); }
            if (primary != null) primary.invalidate();
            if (emblem != null) emblem.setAlpha(.97f + .03f * (float)Math.sin(seconds() * 1.8f));
            scheduleSelf(this, SystemClock.uptimeMillis() + 34);
        }
    };
    Re6LauncherArt() { city = null; animatedCells=false; }
    Re6LauncherArt(Context context) { this(context,false); }
    Re6LauncherArt(Context context,boolean cellular) {
        animatedCells=cellular;
        city = cellular ? null : load(context, "re6_city.webp");
        Random random = new Random(2012);
        for (int j=0;j<px.length;j++) { px[j]=random.nextFloat(); py[j]=random.nextFloat(); speed[j]=.04f+random.nextFloat()*.12f; }
    }
    private static Bitmap load(Context c, String name) {
        try (InputStream in = c.getAssets().open(name)) { return BitmapFactory.decodeStream(in); }
        catch (IOException ex) { return null; }
    }
    void bind(View root, View emblem) { this.root=root; this.emblem=emblem; }
    void highlight(View primary) { this.primary=primary; }
    void setRunning(boolean active) {
        active = active && (city != null || animatedCells) && ValueAnimator.areAnimatorsEnabled();
        if (running == active) return;
        running=active; unscheduleSelf(tick);
        if (active) { start=SystemClock.uptimeMillis(); scheduleSelf(tick,start+34); }
        else if (emblem != null) emblem.setAlpha(1f);
        invalidateSelf();
    }
    private float seconds() { return running ? (SystemClock.uptimeMillis()-start)%180000L/1000f : 0f; }

    @Override protected void onBoundsChange(Rect b) {
        float w=b.width(), h=b.height();
        if(w<=0||h<=0)return;
        unit=h/5.2f;
        if (city != null) {
            float scale=Math.max(w/city.getWidth(),h/city.getHeight());
            float bw=city.getWidth()*scale,bh=city.getHeight()*scale;
            cityRect.set((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);
            fog=new RadialGradient(0,0,1,new int[]{0x706365C8,0x28363E87,0},new float[]{0,.48f,1},Shader.TileMode.CLAMP);
        }
        base=new LinearGradient(0,0,w,h,new int[]{0xFF03040A,0xFF10152D,0xFF060712},null,Shader.TileMode.CLAMP);
        blue=new RadialGradient(w*.68f,h*.48f,w*.56f,new int[]{0x884252A4,0x00202D70},null,Shader.TileMode.CLAMP);
        violet=new RadialGradient(w*.88f,h*.12f,w*.32f,new int[]{0x665C397F,0x002F1A58},null,Shader.TileMode.CLAMP);
        vignette=new RadialGradient(w*.56f,h*.5f,Math.max(w,h)*.66f,new int[]{0,0x22000000,0xD9000000},new float[]{0,.48f,1},Shader.TileMode.CLAMP);
        cellGlow=new RadialGradient(w*.23f,h*.48f,Math.max(w,h)*.58f,
                new int[]{0x75384487,0x20212C61,0},new float[]{0,.46f,1},Shader.TileMode.CLAMP);
        mist=new RadialGradient(0,0,1,new int[]{0x413A4C9E,0x1E383D86,0},new float[]{0,.36f,1},Shader.TileMode.CLAMP);
        if(animatedCells)return; // Main launcher has no polygon mesh or synthetic line grid.
        Random r=new Random(602012);fibres.reset();
        float[] xs=new float[42],ys=new float[42];
        for(int i=0;i<42;i++){
            int col=i%7,row=i/7;
            float x=w*(.12f+col*.16f)+(row%2)*w*.065f+(r.nextFloat()-.5f)*unit*.36f;
            float y=h*(-.10f+row*.24f)+(r.nextFloat()-.5f)*unit*.36f;
            xs[i]=x;ys[i]=y;
            float rx=w*.105f*(.76f+r.nextFloat()*.38f),ry=unit*(.76f+r.nextFloat()*.45f);
            Path cell=new Path();
            float[] vx=new float[6],vy=new float[6];
            for(int k=0;k<6;k++){
                double a=Math.PI*k/3+.16;
                vx[k]=x+(float)Math.cos(a)*rx*(.88f+r.nextFloat()*.22f);
                vy[k]=y+(float)Math.sin(a)*ry*(.88f+r.nextFloat()*.22f);
            }
            for(int k=0;k<6;k++){
                int prev=(k+5)%6,next=(k+1)%6;
                float inX=vx[k]*.76f+vx[prev]*.24f,inY=vy[k]*.76f+vy[prev]*.24f;
                float outX=vx[k]*.76f+vx[next]*.24f,outY=vy[k]*.76f+vy[next]*.24f;
                if(k==0)cell.moveTo(inX,inY);else cell.lineTo(inX,inY);
                cell.quadTo(vx[k],vy[k],outX,outY);
            }
            cell.close();cells[i]=cell;
            membranes[i]=new LinearGradient(x-rx,y-ry,x+rx,y+ry,new int[]{0x804C5385,0x08080916,0x50131E4C,0x90565D91},null,Shader.TileMode.CLAMP);
            if(i>=7){fibres.moveTo(x,y);fibres.cubicTo(x-rx*.8f,y-ry*.65f,xs[i-7]+rx*.8f,ys[i-7]+ry*.4f,xs[i-7],ys[i-7]);}
        }
    }
    private void wash(Canvas c,Shader s,float w,float h){
        p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setShader(s);c.drawRect(0,0,w,h,p);p.setShader(null);
    }
    @Override public void draw(Canvas c){
        Rect b=getBounds();if(base==null||b.isEmpty())return;
        c.save();c.translate(b.left,b.top);float w=b.width(),h=b.height();
        if(city!=null){drawCity(c,w,h);c.restore();return;}
        if(animatedCells){drawAtmosphere(c,w,h);c.restore();return;}
        wash(c,base,w,h);wash(c,blue,w,h);wash(c,violet,w,h);
        for(int i=0;i<cells.length;i++){
            if(cells[i]==null)continue;
            p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setShader(membranes[i]);c.drawPath(cells[i],p);p.setShader(null);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(unit*.072f);p.setColor(0x30373D71);c.drawPath(cells[i],p);
            p.setStrokeWidth(unit*.019f);p.setColor(0x536D78AC);c.drawPath(cells[i],p);
        }
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,unit*.01f));p.setColor(0x285C6CBE);c.drawPath(fibres,p);
        wash(c,vignette,w,h);c.restore();
    }

    // Soft indigo light around the emblem, a dark menu area and subtle drifting atmosphere.
    // All shaders are created on bounds changes, not on animation frames.
    private void drawAtmosphere(Canvas c,float w,float h){
        wash(c,base,w,h);
        wash(c,cellGlow,w,h);
        float t=seconds();
        p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setShader(mist);
        for(int j=0;j<2;j++){
            p.setAlpha(100+(int)(22*Math.sin(t*.32f+j)));
            c.save();
            c.translate(w*(.24f+j*.26f+.055f*(float)Math.sin(t*.14f+j)),h*(.66f+j*.16f));
            c.scale(w*.43f,h*.35f);
            c.drawCircle(0,0,1,p);
            c.restore();
        }
        p.setShader(null);
        for(int j=32;j<px.length;j++){
            float x=((px[j]+t*.003f)%1f)*w,y=(1-((py[j]+t*.005f)%1f))*h;
            p.setColor(0x667D8FB8);
            c.drawCircle(x,y,Math.max(.6f,h*.0014f),p);
        }
        wash(c,vignette,w,h);
    }
    private void drawCity(Canvas c,float w,float h) {
        float t=seconds();
        p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setFilterBitmap(true);
        c.drawBitmap(city,null,cityRect,p);
        p.setColor(0x50040719);c.drawRect(0,0,w,h,p);
        // Preserve the neon highlights rather than applying two full-screen color washes.
        // Soft, slowly drifting fog. Reuse the gradient and paths; no allocations per frame.
        p.setShader(fog);p.setColor(0xFFFFFFFF);p.setAlpha(62);
        for(int j=0;j<3;j++) {
            float x=w*(.18f+j*.32f+.14f*(float)Math.sin(t*.22f+j*2));
            c.save();c.translate(x,h*(.76f+j*.06f));c.scale(w*.46f,h*.24f);c.drawCircle(0,0,1,p);c.restore();
        }
        p.setShader(null);p.setAlpha(255);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1f,h/850f));
        p.setColor(0x305A71B5);c.drawPath(fibres,p);
        // Rain and airborne blue motes, limited to 44 primitives.
        for(int j=0;j<px.length;j++) {
            float y=((py[j]+t*speed[j])%1f)*h;
            float x=((px[j]+t*.009f)%1f)*w;
            if(j<28){p.setColor(0x366D8FC7);c.drawLine(x,y,x-h*.012f,y+h*.046f,p);}
            else {p.setStyle(Paint.Style.FILL);p.setColor(0x998C9FFF);c.drawCircle(x,h-y,Math.max(1f,h*.0024f),p);p.setStyle(Paint.Style.STROKE);}
        }
        wash(c,vignette,w,h);
    }
    static Drawable selection(boolean primary){return selection(primary,false);}
    static Drawable selection(boolean primary,boolean animated){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},new Flare(true,animated));
        s.addState(new int[]{android.R.attr.state_focused},new Flare(true,animated));
        s.addState(new int[0],primary?new Flare(false,animated):new ColorDrawable(0));
        return s;
    }
    private static final class Flare extends Drawable{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean active,animated;
        // Two soft Gaussian-like radial gradients, no strokes, lines or solid cores.
        private final Shader halo=new RadialGradient(0,0,1,
                new int[]{0xB88DA8FF,0x80536EEF,0x35434BC1,0x0A293A94,0},
                new float[]{0,.19f,.43f,.72f,1},Shader.TileMode.CLAMP);
        private final Shader inner=new RadialGradient(0,0,1,
                new int[]{0xC6C3D6FF,0x765A7CF9,0x164960D2,0},
                new float[]{0,.22f,.62f,1},Shader.TileMode.CLAMP);
        private float cx,cy,rx,ry;
        private int opacity=255;
        Flare(boolean active,boolean animated){this.active=active;this.animated=animated;}
        @Override protected void onBoundsChange(Rect b){
            cx=b.left+b.width()*.45f;
            cy=b.top+b.height()*.54f;
            rx=b.width()*.44f;
            ry=b.height()*.46f;
        }
        @Override public void draw(Canvas c){
            if(rx<=0||ry<=0)return;
            float pulse=1f;
            if(animated&&ValueAnimator.areAnimatorsEnabled())
                pulse=.90f+.10f*(float)Math.sin(SystemClock.uptimeMillis()%3000L*Math.PI/1500.0);
            int alpha=(int)(opacity*(active?.90f:.58f)*pulse);
            p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);
            c.save();c.translate(cx,cy);c.scale(rx,ry);
            p.setShader(halo);p.setAlpha(alpha);c.drawCircle(0,0,1,p);
            c.restore();
            c.save();c.translate(cx,cy);c.scale(rx*.65f,ry*.58f);
            p.setShader(inner);p.setAlpha(alpha*2/3);c.drawCircle(0,0,1,p);
            c.restore();
            p.setShader(null);p.setAlpha(255);
        }
        @Override public void setAlpha(int a){opacity=a;invalidateSelf();}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    /** A stylized six with branching filaments, not an official logo asset. */
    static final class Emblem extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path outline=new Path(),threads=new Path();
        private Shader shade;
        private final Bitmap official;
        private final RectF dest = new RectF();
        Emblem(Context c){super(c);official=load(c,"re6_logo.webp");setContentDescription("Resident Evil 6");}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            super.onSizeChanged(w,h,ow,oh);if(w<=0||h<=0)return;
            if(official!=null){float scale=Math.min((float)w/official.getWidth(),(float)h/official.getHeight());float bw=official.getWidth()*scale,bh=official.getHeight()*scale;dest.set((w-bw)/2,(h-bh)/2,(w+bw)/2,(h+bh)/2);return;}
            p.setTypeface(Typeface.create("serif",Typeface.ITALIC));p.setTextSize(h*.95f);outline.reset();
            p.getTextPath("6",0,1,(w-p.measureText("6"))/2,h*.83f,outline);
            shade=new LinearGradient(0,0,w,h,new int[]{0xFFF4ECF9,0xFF6671C1,0xFFC4A8DD,0xFFE4E7FF},null,Shader.TileMode.CLAMP);
            threads.reset();Random r=new Random(6);
            for(int i=0;i<56;i++){float x=r.nextFloat()*w,y=r.nextFloat()*h;threads.moveTo(x,y);threads.lineTo(x+(r.nextFloat()-.5f)*w*.5f,y+(r.nextFloat()-.5f)*h*.45f);}
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(official!=null){p.setShader(null);p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setFilterBitmap(true);c.drawBitmap(official,null,dest,p);return;}
            if(shade==null)return;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0x604C64D4);c.drawPath(outline,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setShader(shade);c.drawPath(outline,p);p.setShader(null);
            c.save();c.clipPath(outline);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);p.setColor(0xAEE6D8F8);c.drawPath(threads,p);c.restore();
        }
    }
    @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
