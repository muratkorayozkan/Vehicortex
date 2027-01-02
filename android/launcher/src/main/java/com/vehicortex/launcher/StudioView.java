package com.vehicortex.launcher;

import android.content.Context;
import android.graphics.*;
import android.widget.ImageView;
import com.vehicortex.vehicle.VehicleState.Signal;
import java.util.EnumSet;

/** Coordinates relative to the fixed 500 x 313 studio composition. */
final class StudioView extends ImageView {
    private static final int AMBER=0xffffb34c;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG), edge=new Paint();
    private final RectF image=new RectF();
    private final Path front=new Path(), rear=new Path();
    private final int background;
    private final boolean turkish;
    private EnumSet<Signal> active=EnumSet.noneOf(Signal.class);
    private String warning="";
    private final Shader white=halo(0xffe6f6ff), red=halo(0xffff2039), amber=halo(AMBER);

    StudioView(Context context,int background,boolean turkish){
        super(context);
        this.background=background;
        this.turkish=turkish;
        front.moveTo(299,113);front.lineTo(330,63);front.lineTo(361,57);
        front.lineTo(367,104);front.lineTo(370,188);front.lineTo(302,211);front.close();
        rear.moveTo(367,57);rear.lineTo(400,62);rear.lineTo(434,98);
        rear.lineTo(433,134);rear.lineTo(407,177);rear.lineTo(374,187);rear.close();
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(Typeface.DEFAULT_BOLD);
    }

    void update(EnumSet<Signal> next){
        if(active.equals(next))return;
        active=next;
        StringBuilder description=new StringBuilder(tr("Vehicle status"));
        for(Signal s:active)description.append(", ").append(tr(s.label));
        setContentDescription(description.toString());
        // Right doors are hidden in this view. Identify them without lighting the left side.
        warning=has(Signal.OPENINGS)?tr("Opening detected"):
            has(Signal.DOOR_FR)&&has(Signal.DOOR_RR)?tr("Front right door")+" · "+tr("Rear right door"):
            has(Signal.DOOR_FR)?tr("Front right door"):has(Signal.DOOR_RR)?tr("Rear right door"):"";
        invalidate();
    }
    private String tr(String key){return LauncherStrings.get(key,turkish);}
    private boolean has(Signal s){return active.contains(s);}

    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        if(getDrawable()==null)return;
        image.set(getDrawable().getBounds());
        getImageMatrix().mapRect(image);
        if(image.isEmpty())return;
        int clear=background&0xffffff;
        edge.setShader(new LinearGradient(image.left,0,image.right,0,
            new int[]{background,clear,clear,background},new float[]{0,.065f,.935f,1},Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(image.isEmpty())return;
        c.drawRect(image,edge);
        if(active.isEmpty())return;
        c.save();
        c.translate(image.left,image.top);
        c.scale(image.width()/500f,image.height()/313f);
        if(has(Signal.HEADLIGHTS)||has(Signal.ILLUMINATION)){
            glow(c,white,220,163,32,17); glow(c,white,48,161,12,14);
        }
        if(has(Signal.LEFT_INDICATOR))glow(c,amber,243,158,19,12);
        if(has(Signal.RIGHT_INDICATOR))glow(c,amber,44,155,13,12);
        if(has(Signal.BRAKE_LIGHT))glow(c,red,465,117,17,24);
        if(has(Signal.REVERSE)){
            glow(c,white,466,130,15,11);
            ink.setColor(0xff152127);c.drawCircle(467,73,18,ink);
            ink.setColor(Color.WHITE);ink.setTextSize(24);c.drawText("R",467,81,ink);
        }
        if(has(Signal.DOOR_FL))outline(c,front);
        if(has(Signal.DOOR_RL))outline(c,rear);
        if(has(Signal.TRUNK)){
            ink.setColor(AMBER);ink.setStrokeWidth(4);c.drawLine(433,96,461,102,ink);
            ink.setTextSize(20);c.drawText(tr("Trunk"),411,38,ink);
        }
        if(!warning.isEmpty()){
            ink.setTextSize(22);
            float half=ink.measureText(warning)/2+14;
            ink.setColor(0xf015191e);c.drawRoundRect(250-half,269,250+half,307,18,18,ink);
            ink.setColor(AMBER);c.drawText(warning,250,296,ink);
        }
        c.restore();
    }

    private void outline(Canvas c,Path path){
        ink.setColor(0x44ffad36);c.drawPath(path,ink);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(3);ink.setColor(AMBER);
        c.drawPath(path,ink);ink.setStyle(Paint.Style.FILL);
    }
    private static Shader halo(int color){
        return new RadialGradient(0,0,1,new int[]{color,color,color&0xffffff},
            new float[]{0,.23f,1},Shader.TileMode.CLAMP);
    }
    private void glow(Canvas c,Shader shader,float x,float y,float w,float h){
        c.save();c.translate(x,y);c.scale(w,h);
        ink.setColor(Color.WHITE);ink.setShader(shader);c.drawCircle(0,0,1,ink);
        ink.setShader(null);c.restore();
    }
}
