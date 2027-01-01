package com.vehicortex.launcher;

import com.vehicortex.vehicle.VehicleState;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Original dynamic vehicle illustration, not a calibrated model or safety display. */
final class CockpitGraphic extends View {
    private final VehicleState state;
    private final VehicleState.Signal signal;
    private final boolean light,turkish;
    private final int carColor;
    private final Paint p=new Paint(3);
    CockpitGraphic(Context c,VehicleState state,VehicleState.Signal signal,boolean light,boolean turkish,int carColor){
        super(c);this.state=state;this.signal=signal;this.light=light;this.turkish=turkish;this.carColor=carColor;
        setContentDescription(signal==null?tr("Vehicle status schematic"):tr(signal.label)+" "+tr("gauge"));
    }
    private String tr(String s){return LauncherStrings.get(s,turkish);}
    private void color(int c){p.setStyle(Paint.Style.FILL);p.setColor(c);}
    private void line(Canvas c,float x,float y,float x2,float y2,int col,float w){color(col);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    private void box(Canvas c,float l,float t,float r,float b,float radius,int col){color(col);c.drawRoundRect(l,t,r,b,radius,radius,p);}
    private void label(Canvas c,String s,float x,float y,float size,int col){color(col);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));c.drawText(s,x,y,p);}
    private void lamp(Canvas c,float l,float t,float r,float b,VehicleState.Signal signal,long now,int on,int off,int unknown){
        VehicleState.Reading value=state.read(signal,now);
        if(value!=null){box(c,l,t,r,b,2,value.value==1?on:off);return;}
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(0.7f);p.setColor(unknown);c.drawRoundRect(l,t,r,b,2,2,p);
    }
    private int shade(int base,float f){return Color.rgb(Math.min(255,Math.round(Color.red(base)*f)),Math.min(255,Math.round(Color.green(base)*f)),Math.min(255,Math.round(Color.blue(base)*f)));}
    private void polygon(Canvas c,int col,float... xy){color(col);Path path=polygonPath(xy);c.drawPath(path,p);}
    private Path polygonPath(float... xy){Path path=new Path();path.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)path.lineTo(xy[i],xy[i+1]);path.close();return path;}
    private void gradient(Canvas c,Path path,int a,int b,float y1,float y2){color(a);p.setShader(new LinearGradient(0,y1,0,y2,a,b,Shader.TileMode.CLAMP));c.drawPath(path,p);p.setShader(null);}
    private void outline(Canvas c,Path path,int col,float w){p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(w);p.setColor(col);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);}
    private final float[] doorAngles=new float[4],doorTargets=new float[4];
    private long lastFrame;
    private boolean movingDoor;
    private void hingedDoor(Canvas c,VehicleState.Signal signal,int index,float x,float y,float width,boolean lower,long now,int muted,float dt){
        VehicleState.Reading reading=state.read(signal,now);
        float target=reading!=null&&reading.value==1?48f:0f;
        float angle=doorAngles[index];
        if(target!=doorTargets[index]){doorTargets[index]=target;dt=Math.min(dt,.016f);}
        float step=dt*240;
        angle=angle<target?Math.min(target,angle+step):Math.max(target,angle-step);doorAngles[index]=angle;
        if(angle!=target)movingDoor=true;
        float sign=lower?1:-1;
        if(angle>0){
            polygon(c,0xff111a22,x,y,x+width,y,x+width,y-sign*7,x+3,y-sign*7);
            c.save();c.rotate(sign*angle,x,y);
            Path panel=polygonPath(x,y,x+width,y,x+width-1,y-sign*7,x+4,y-sign*7);
            gradient(c,panel,shade(carColor,1.38f),shade(carColor,.63f),y-7,y+7);
            outline(c,panel,0xffffb36b,1.25f);
            line(c,x+9,y-sign*4,x+width-8,y-sign*4,0xff182b3b,.9f);
            c.restore();
        }else if(reading==null){label(c,"?",x+width/2,y+sign*5+3,7,muted);}
    }
    /** A layered, original Egea sedan-inspired illustration, viewed from above, nose left.
     * Driver-side doors are on the lower edge; nothing is inferred from an aggregate opening. */
    private void drawVehicle(Canvas c,long now,int mut,int track){
        float dt=lastFrame==0?.25f:Math.max(.001f,Math.min(.25f,(now-lastFrame)/1000f));lastFrame=now;movingDoor=false;
        boolean headlights=state.active(VehicleState.Signal.HEADLIGHTS,now);
        boolean illumination=state.active(VehicleState.Signal.ILLUMINATION,now);
        boolean exteriorLight=headlights||(state.read(VehicleState.Signal.HEADLIGHTS,now)==null&&illumination);
        boolean openings=state.active(VehicleState.Signal.OPENINGS,now);
        // Coordinates: 320 x 140; sedan body 202 x 64; space for independent hinged doors.
        if(exteriorLight){
            color(0x66fff2b8);p.setShader(new LinearGradient(20,0,63,0,0x00fff2b8,0x80fff2b8,Shader.TileMode.CLAMP));
            c.drawPath(polygonPath(64,48,16,30,16,61,54,60),p);c.drawPath(polygonPath(64,92,16,79,16,110,54,80),p);p.setShader(null);
        }
        color(light?0x28627185:0x75000610);c.drawOval(47,40,278,110,p);
        for(float x:new float[]{83,224})for(float y:new float[]{38,94}){
            box(c,x-10,y,x+12,y+10,3,0xff11171f);box(c,x-7,y+1,x+9,y+9,2,0xff303d48);
        }
        Path body=new Path();body.moveTo(53,50);body.cubicTo(57,41,66,37,82,37);body.lineTo(222,37);body.cubicTo(240,37,254,42,264,51);body.quadTo(268,70,264,89);body.cubicTo(254,98,240,103,222,103);body.lineTo(82,103);body.cubicTo(66,103,57,99,53,90);body.quadTo(49,70,53,50);body.close();
        gradient(c,body,shade(carColor,1.65f),shade(carColor,.70f),37,103);outline(c,body,shade(carColor,1.85f),.7f);
        // Egea's wide honeycomb grille, long hood creases, three-box sedan proportions.
        box(c,52,55,60,85,2,0xff111a22);for(int j=0;j<5;j++)line(c,54,59+j*5,58,59+j*5,0xff788c98,.65f);
        box(c,54,67,60,73,2,0xffa34548);
        line(c,64,48,109,51,shade(carColor,.65f),1);line(c,64,92,109,89,shade(carColor,.65f),1);
        Path cabin=polygonPath(106,41,191,41,222,49,222,91,191,99,106,99,89,88,89,52);
        gradient(c,cabin,0xff3a4e5e,0xff0b1726,39,101);outline(c,cabin,0xff152638,1.1f);
        Path roof=polygonPath(123,49,181,49,194,55,194,85,181,91,123,91,111,84,111,56);
        gradient(c,roof,shade(carColor,1.62f),shade(carColor,.87f),48,92);outline(c,roof,shade(carColor,1.15f),.7f);
        line(c,101,48,114,57,0xffa3b4c2,.7f);line(c,101,92,114,83,0xffa3b4c2,.7f);
        line(c,201,48,191,56,0xff708498,.8f);line(c,201,92,191,84,0xff708498,.8f);
        line(c,151,41,151,49,0xff101b2a,2);line(c,151,91,151,99,0xff101b2a,2);
        box(c,94,32,106,39,3,shade(carColor,1.3f));box(c,94,101,106,108,3,shade(carColor,.85f));
        line(c,151,37,151,48,0xff182937,.9f);line(c,151,92,151,103,0xff182937,.9f);
        line(c,140,39,148,39,0xffd2dde4,1);line(c,140,101,148,101,0xffa2b4c6,1);
        line(c,183,39,191,39,0xffd2dde4,1);line(c,183,101,191,101,0xffa2b4c6,1);
        line(c,226,44,239,49,shade(carColor,1.6f),1);line(c,226,96,239,91,shade(carColor,.7f),1);
        line(c,245,51,245,89,shade(carColor,.67f),.9f);
        // Detailed light housing + actual confirmed light state. General illumination is not high beam.
        polygon(c,exteriorLight?0xfffff5bd:0xff506473,56,50,70,41,79,43,67,52);
        polygon(c,exteriorLight?0xfffff5bd:0xff506473,56,90,70,99,79,97,67,88);
        if(exteriorLight){line(c,60,49,72,45,0xffffffff,1.6f);line(c,60,91,72,95,0xffffffff,1.6f);}
        int tail=state.active(VehicleState.Signal.BRAKE_LIGHT,now)?0xffff344b:0xff77303d;
        polygon(c,tail,247,43,260,48,263,57,255,56);polygon(c,tail,247,97,260,92,263,83,255,84);
        lamp(c,65,43,72,46,VehicleState.Signal.RIGHT_INDICATOR,now,0xffffb744,track,mut);
        lamp(c,65,94,72,97,VehicleState.Signal.LEFT_INDICATOR,now,0xffffb744,track,mut);
        lamp(c,255,61,263,65,VehicleState.Signal.REVERSE,now,0xffefffff,track,mut);
        lamp(c,255,75,263,79,VehicleState.Signal.REVERSE,now,0xffefffff,track,mut);
        hingedDoor(c,VehicleState.Signal.DOOR_FR,0,104,37,47,false,now,mut,dt);
        hingedDoor(c,VehicleState.Signal.DOOR_FL,1,104,103,47,true,now,mut,dt);
        hingedDoor(c,VehicleState.Signal.DOOR_RR,2,152,37,42,false,now,mut,dt);
        hingedDoor(c,VehicleState.Signal.DOOR_RL,3,152,103,42,true,now,mut,dt);
        if(state.active(VehicleState.Signal.TRUNK,now))line(c,261,55,261,85,0xffffa657,4);
        boolean frontLeft=state.active(VehicleState.Signal.DOOR_FL,now),frontRight=state.active(VehicleState.Signal.DOOR_FR,now);
        boolean other=state.active(VehicleState.Signal.DOOR_RL,now)||state.active(VehicleState.Signal.DOOR_RR,now)||state.active(VehicleState.Signal.TRUNK,now);
        String footer=state.isDemo()?tr("DEMO"):"Fiat Egea";
        if(frontLeft)footer+=" · "+tr("Front left door");if(frontRight)footer+=" · "+tr("Front right door");
        if(openings&&!frontLeft&&!frontRight&&!other)footer+=" · "+tr("Opening detected");
        if(illumination||headlights)footer+=" · "+tr("Illumination");
        if(!state.isDemo()&&state.read(VehicleState.Signal.OPENINGS,now)==null&&state.read(VehicleState.Signal.ILLUMINATION,now)==null&&!frontLeft&&!frontRight&&!other&&!headlights)footer+=" · "+tr("Status unavailable");
        String description=tr("Vehicle status schematic")+" · "+footer;
        if(!android.text.TextUtils.equals(getContentDescription(),description))setContentDescription(description);
        label(c,footer,160,156,8.5f,(openings||frontLeft||frontRight||other)?0xffffa657:mut);
        if(movingDoor)postInvalidateOnAnimation();
    }
    /** On shallow cockpit cards put the readout beside the arc, not inside it. */
    private void compactGauge(Canvas c,long now,int fg,int mut,int track,int accent){
        RectF rect=new RectF(8,5,60,57);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3.5f);p.setColor(track);p.setStrokeCap(Paint.Cap.ROUND);c.drawArc(rect,140,260,false,p);
        VehicleState.Reading r=state.read(signal,now);
        double range=signal==VehicleState.Signal.RPM?6000:220;
        if(r!=null){p.setColor(accent);c.drawArc(rect,140,(float)(260*Math.min(1,r.value/range)),false,p);}
        for(int i=0;i<=10;i++){double a=Math.toRadians(140+i*26);line(c,34+22*(float)Math.cos(a),31+22*(float)Math.sin(a),34+24*(float)Math.cos(a),31+24*(float)Math.sin(a),mut,.8f);}
        label(c,r==null?"—":String.format(turkish?new java.util.Locale("tr","TR"):java.util.Locale.ENGLISH,"%.0f",r.value),117,27,30,fg);
        label(c,signal.unit,117,42,13,mut);label(c,tr(state.source(signal,now)),117,56,10,mut);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);boolean compact=signal!=null&&getHeight()<80*getResources().getDisplayMetrics().density;
        float width=signal==null?320f:180f,height=signal==null?160f:compact?64f:125f;
        float scale=Math.min(getWidth()/width,getHeight()/height);
        if(scale<=0)return;c.save();c.translate((getWidth()-width*scale)/2,(getHeight()-height*scale)/2);c.scale(scale,scale);
        long now=SystemClock.elapsedRealtime();int fg=light?0xff14263a:0xffedf5fa,mut=light?0xff465e73:0xffa2b4c6,track=light?0xffc6d5df:0xff344457,accent=light?0xff08776e:0xff64dfc7;
        if(compact){compactGauge(c,now,fg,mut,track,accent);}
        else if(signal!=null){
            RectF rect=new RectF(36,8,144,116);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(track);p.setStrokeCap(Paint.Cap.ROUND);c.drawArc(rect,140,260,false,p);
            VehicleState.Reading r=state.read(signal,now);double range=signal==VehicleState.Signal.RPM?6000:220;
            if(r!=null){p.setColor(accent);c.drawArc(rect,140,(float)(260*Math.min(1,r.value/range)),false,p);}
            for(int i=0;i<=10;i++){double a=Math.toRadians(140+i*26);line(c,90+46*(float)Math.cos(a),62+46*(float)Math.sin(a),90+50*(float)Math.cos(a),62+50*(float)Math.sin(a),mut,1);}
            label(c,r==null?"—":String.format(turkish?new java.util.Locale("tr","TR"):java.util.Locale.ENGLISH,"%.0f",r.value),90,68,31,fg);label(c,signal.unit,90,84,12,mut);
            label(c,tr(state.source(signal,now)),90,112,10,mut);
        }else{drawVehicle(c,now,mut,track);
        }c.restore();
    }
}
