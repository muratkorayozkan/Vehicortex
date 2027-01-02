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
    private final Path bodyPaint=new Path();
    private final Paint tint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF source=new RectF(0,0,1200,751);
    private final boolean recolor;
    private EnumSet<Signal> active=EnumSet.noneOf(Signal.class);
    private String warning="";
    private final Shader white=halo(0xffe6f6ff), red=halo(0xffff2039), amber=halo(AMBER);

    StudioView(Context context,int background,boolean turkish,String color){
        super(context);
        this.background=background;
        this.turkish=turkish;
        recolor="Blue".equals(color)||"Graphite".equals(color);
        float[] matrix="Blue".equals(color)?
            new float[]{.57f,0,0,0,0, 0,.76f,0,0,0, 0,0,.96f,0,0, 0,0,0,1,0}:
            new float[]{.56f,0,0,0,0, 0,.59f,0,0,0, 0,0,.63f,0,0, 0,0,0,1,0};
        tint.setColorFilter(new ColorMatrixColorFilter(matrix));
        // Body panels in the source photograph. Keep windows, rims, lamps and trim untouched.
        bodyPaint.moveTo(116,352);bodyPaint.cubicTo(137,310,207,283,306,263);bodyPaint.lineTo(354,261);
        bodyPaint.cubicTo(469,270,579,280,681,270);bodyPaint.cubicTo(697,291,641,301,522,331);
        bodyPaint.cubicTo(454,352,304,340,145,335);bodyPaint.close();
        bodyPaint.moveTo(145,336);bodyPaint.cubicTo(261,348,420,345,522,331);
        bodyPaint.lineTo(563,354);bodyPaint.cubicTo(478,365,424,374,381,384);bodyPaint.lineTo(143,374);
        bodyPaint.lineTo(116,351);bodyPaint.close();
        bodyPaint.moveTo(522,331);bodyPaint.cubicTo(618,309,703,290,713,265);
        bodyPaint.lineTo(736,273);bodyPaint.lineTo(756,337);bodyPaint.lineTo(755,485);
        bodyPaint.lineTo(740,507);bodyPaint.cubicTo(749,429,728,373,687,369);
        bodyPaint.cubicTo(650,363,622,387,606,419);bodyPaint.lineTo(599,399);
        bodyPaint.cubicTo(615,376,594,351,563,354);bodyPaint.close();
        bodyPaint.moveTo(756,282);bodyPaint.lineTo(1025,244);bodyPaint.lineTo(1043,262);
        bodyPaint.cubicTo(1063,259,1096,262,1110,274);bodyPaint.lineTo(1114,304);
        bodyPaint.lineTo(1125,339);bodyPaint.lineTo(1127,429);bodyPaint.lineTo(1113,450);
        bodyPaint.cubicTo(1120,371,1095,334,1067,337);bodyPaint.cubicTo(1037,340,1023,369,1014,429);
        bodyPaint.lineTo(1003,482);bodyPaint.lineTo(742,550);bodyPaint.lineTo(750,516);
        bodyPaint.lineTo(758,480);bodyPaint.close();
        bodyPaint.moveTo(96,414);bodyPaint.lineTo(112,419);bodyPaint.cubicTo(128,466,306,477,408,449);
        bodyPaint.cubicTo(460,434,541,451,606,397);bodyPaint.lineTo(633,416);
        bodyPaint.cubicTo(602,446,597,504,600,563);bodyPaint.cubicTo(577,575,489,580,401,571);
        bodyPaint.lineTo(151,567);bodyPaint.cubicTo(107,562,94,553,88,541);bodyPaint.lineTo(111,550);
        bodyPaint.lineTo(116,500);bodyPaint.lineTo(90,473);bodyPaint.lineTo(85,454);bodyPaint.close();
        // Holes in the bumper and door furniture.
        bodyPaint.setFillType(Path.FillType.EVEN_ODD);
        bodyPaint.addRoundRect(118,498,420,557,18,18,Path.Direction.CW);
        bodyPaint.addRoundRect(422,480,566,549,24,24,Path.Direction.CW);
        bodyPaint.addRoundRect(878,284,924,311,8,8,Path.Direction.CW);
        bodyPaint.addRoundRect(1004,268,1041,294,8,8,Path.Direction.CW);
        bodyPaint.moveTo(481,140);bodyPaint.cubicTo(588,107,738,110,839,115);
        bodyPaint.cubicTo(812,121,783,132,761,142);bodyPaint.cubicTo(664,130,566,131,481,140);bodyPaint.close();
        bodyPaint.moveTo(706,262);bodyPaint.cubicTo(748,172,767,131,841,119);
        bodyPaint.cubicTo(926,111,1015,155,1041,224);bodyPaint.lineTo(1061,242);
        bodyPaint.lineTo(1030,240);bodyPaint.cubicTo(995,161,929,130,850,130);
        bodyPaint.cubicTo(779,140,758,201,736,268);bodyPaint.close();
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
        if(recolor&&getDrawable() instanceof android.graphics.drawable.BitmapDrawable){
            c.save();c.translate(image.left,image.top);c.scale(image.width()/1200f,image.height()/751f);
            c.clipPath(bodyPaint);
            c.drawBitmap(((android.graphics.drawable.BitmapDrawable)getDrawable()).getBitmap(),null,source,tint);
            c.restore();
        }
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
