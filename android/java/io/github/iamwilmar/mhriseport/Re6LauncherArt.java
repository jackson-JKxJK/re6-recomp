package io.github.iamwilmar.mhriseport;

import android.content.Context;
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
    @Override protected void onBoundsChange(Rect b) {
        float w=b.width(), h=b.height();
        if(w<=0||h<=0)return;
        unit=h/5.2f;
        base=new LinearGradient(0,0,w,h,new int[]{0xFF03040A,0xFF10152D,0xFF060712},null,Shader.TileMode.CLAMP);
        blue=new RadialGradient(w*.68f,h*.48f,w*.56f,new int[]{0x884252A4,0x00202D70},null,Shader.TileMode.CLAMP);
        violet=new RadialGradient(w*.88f,h*.12f,w*.32f,new int[]{0x665C397F,0x002F1A58},null,Shader.TileMode.CLAMP);
        vignette=new RadialGradient(w*.56f,h*.5f,Math.max(w,h)*.66f,new int[]{0,0x22000000,0xD9000000},new float[]{0,.48f,1},Shader.TileMode.CLAMP);
        Random r=new Random(602012);fibres.reset();
        float[] xs=new float[42],ys=new float[42];
        for(int i=0;i<42;i++){
            int col=i%7,row=i/7;
            float x=w*(.12f+col*.16f)+(row%2)*w*.065f+(r.nextFloat()-.5f)*unit*.36f;
            float y=h*(-.10f+row*.24f)+(r.nextFloat()-.5f)*unit*.36f;
            xs[i]=x;ys[i]=y;
            float rx=w*.105f*(.76f+r.nextFloat()*.38f),ry=unit*(.76f+r.nextFloat()*.45f);
            Path cell=new Path();
            for(int k=0;k<6;k++){
                double a=Math.PI*k/3+.16;
                float qx=x+(float)Math.cos(a)*rx*(.88f+r.nextFloat()*.22f);
                float qy=y+(float)Math.sin(a)*ry*(.88f+r.nextFloat()*.22f);
                if(k==0)cell.moveTo(qx,qy);else cell.lineTo(qx,qy);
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
    static Drawable selection(boolean primary){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed},new Flare(true));
        s.addState(new int[]{android.R.attr.state_focused},new Flare(true));
        s.addState(new int[0],primary?new Flare(false):new ColorDrawable(0));
        return s;
    }
    private static final class Flare extends Drawable{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean active;
        private Shader halo,line;
        Flare(boolean a){active=a;}
        @Override protected void onBoundsChange(Rect b){
            if(b.isEmpty())return;
            halo=new LinearGradient(0,b.top,0,b.bottom,new int[]{0,active?0xA44550BE:0x60333A92,active?0x704056A8:0x404A4D83,0},new float[]{0,.46f,.65f,1},Shader.TileMode.CLAMP);
            line=new LinearGradient(b.left,0,b.right,0,new int[]{0,0xAA5579F9,0xE3C4CCFF,0x665052D0,0},new float[]{0,.18f,.44f,.78f,1},Shader.TileMode.CLAMP);
        }
        @Override public void draw(Canvas c){
            if(halo==null)return;Rect b=getBounds();p.setShader(halo);c.drawRect(b,p);
            p.setShader(line);p.setAlpha(active?255:155);float y=b.exactCenterY();c.drawRect(b.left,y-1,b.right,y+1,p);p.setShader(null);p.setAlpha(255);
        }
        @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
    /** A stylized six with branching filaments, not an official logo asset. */
    static final class Emblem extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path outline=new Path(),threads=new Path();
        private Shader shade;
        Emblem(Context c){super(c);setContentDescription("6");}
        @Override protected void onSizeChanged(int w,int h,int ow,int oh){
            super.onSizeChanged(w,h,ow,oh);if(w<=0||h<=0)return;
            p.setTypeface(Typeface.create("serif",Typeface.ITALIC));p.setTextSize(h*.95f);outline.reset();
            p.getTextPath("6",0,1,(w-p.measureText("6"))/2,h*.83f,outline);
            shade=new LinearGradient(0,0,w,h,new int[]{0xFFF4ECF9,0xFF6671C1,0xFFC4A8DD,0xFFE4E7FF},null,Shader.TileMode.CLAMP);
            threads.reset();Random r=new Random(6);
            for(int i=0;i<56;i++){float x=r.nextFloat()*w,y=r.nextFloat()*h;threads.moveTo(x,y);threads.lineTo(x+(r.nextFloat()-.5f)*w*.5f,y+(r.nextFloat()-.5f)*h*.45f);}
        }
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);if(shade==null)return;
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(0x604C64D4);c.drawPath(outline,p);
            p.setStyle(Paint.Style.FILL);p.setColor(0xFFFFFFFF);p.setShader(shade);c.drawPath(outline,p);p.setShader(null);
            c.save();c.clipPath(outline);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);p.setColor(0xAEE6D8F8);c.drawPath(threads,p);c.restore();
        }
    }
    @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
