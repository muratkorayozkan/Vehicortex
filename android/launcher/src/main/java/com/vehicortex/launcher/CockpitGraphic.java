package com.vehicortex.launcher;

import com.vehicortex.vehicle.VehicleState;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Original schematic, not a vehicle model or a safety display. */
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
    private void door(Canvas c,VehicleState.Signal signal,float x,float y,float openX,float openY,long now,int muted){
        VehicleState.Reading value=state.read(signal,now);
        if(value==null)label(c,"?",x<90?x-9:x+9,y+4,8,muted);
        else if(value.value==1)line(c,x,y,openX,openY,0xffffa657,5);
        else line(c,x,y,x,y+17,muted,1);
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float scale=Math.min(getWidth()/180f,getHeight()/125f);
        if(scale<=0)return;c.save();c.translate((getWidth()-180*scale)/2,(getHeight()-125*scale)/2);c.scale(scale,scale);
        long now=SystemClock.elapsedRealtime();int fg=light?0xff14263a:0xffedf5fa,mut=light?0xff465e73:0xffa2b4c6,track=light?0xffc6d5df:0xff344457,accent=light?0xff08776e:0xff64dfc7;
        if(signal!=null){
            RectF rect=new RectF(36,8,144,116);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(track);p.setStrokeCap(Paint.Cap.ROUND);c.drawArc(rect,140,260,false,p);
            VehicleState.Reading r=state.read(signal,now);double range=signal==VehicleState.Signal.RPM?6000:220;
            if(r!=null){p.setColor(accent);c.drawArc(rect,140,(float)(260*Math.min(1,r.value/range)),false,p);}
            for(int i=0;i<=10;i++){double a=Math.toRadians(140+i*26);line(c,90+46*(float)Math.cos(a),62+46*(float)Math.sin(a),90+50*(float)Math.cos(a),62+50*(float)Math.sin(a),mut,1);}
            label(c,r==null?"—":String.format(turkish?new java.util.Locale("tr","TR"):java.util.Locale.ENGLISH,"%.0f",r.value),90,68,31,fg);label(c,signal.unit,90,84,12,mut);
            label(c,tr(state.source(signal,now)),90,112,10,mut);
        }else{
            // Top-down original sedan silhouette. Each light is based on its own timestamped
            // reading; the outlined question marks distinguish missing from known OFF.
            VehicleState.Signal[] status={VehicleState.Signal.HEADLIGHTS,VehicleState.Signal.LEFT_INDICATOR,VehicleState.Signal.RIGHT_INDICATOR,VehicleState.Signal.BRAKE_LIGHT,VehicleState.Signal.REVERSE,VehicleState.Signal.DOOR_FL,VehicleState.Signal.DOOR_FR,VehicleState.Signal.DOOR_RL,VehicleState.Signal.DOOR_RR,VehicleState.Signal.TRUNK};
            int known=0;for(VehicleState.Signal s:status)if(state.read(s,now)!=null)known++;
            boolean illumination=state.active(VehicleState.Signal.ILLUMINATION,now);
            boolean openings=state.active(VehicleState.Signal.OPENINGS,now);
            boolean headlights=state.active(VehicleState.Signal.HEADLIGHTS,now);
            if(headlights){color(0x66f9e18e);Path beam=new Path();beam.moveTo(70,18);beam.lineTo(43,1);beam.lineTo(137,1);beam.lineTo(110,18);beam.close();c.drawPath(beam,p);}
            box(c,56,26,64,44,2,track);box(c,116,26,124,44,2,track);box(c,56,86,64,104,2,track);box(c,116,86,124,104,2,track);
            color(carColor);Path silhouette=new Path();silhouette.moveTo(75,12);silhouette.quadTo(90,9,105,12);silhouette.quadTo(117,17,118,35);silhouette.lineTo(116,95);silhouette.quadTo(115,109,104,111);silhouette.lineTo(76,111);silhouette.quadTo(64,109,63,95);silhouette.lineTo(62,35);silhouette.quadTo(63,17,75,12);silhouette.close();c.drawPath(silhouette,p);
            box(c,68,30,112,48,6,0xff152638);box(c,69,79,111,94,5,0xff152638);box(c,70,50,110,77,5,0xff7291a7);
            line(c,69,48,69,79,0xff273d50,1);line(c,111,48,111,79,0xff273d50,1);
            if(illumination&&state.read(VehicleState.Signal.HEADLIGHTS,now)==null){box(c,68,17,80,23,2,0xffffed9b);box(c,100,17,112,23,2,0xffffed9b);}
            else {lamp(c,68,17,80,23,VehicleState.Signal.HEADLIGHTS,now,0xffffed9b,track,mut);
            lamp(c,100,17,112,23,VehicleState.Signal.HEADLIGHTS,now,0xffffed9b,track,mut);}
            lamp(c,68,102,80,108,VehicleState.Signal.BRAKE_LIGHT,now,0xffff575d,track,mut);
            lamp(c,100,102,112,108,VehicleState.Signal.BRAKE_LIGHT,now,0xffff575d,track,mut);
            lamp(c,82,102,88,108,VehicleState.Signal.REVERSE,now,0xffeaffff,track,mut);
            lamp(c,92,102,98,108,VehicleState.Signal.REVERSE,now,0xffeaffff,track,mut);
            door(c,VehicleState.Signal.DOOR_FL,64,46,42,60,now,mut);
            door(c,VehicleState.Signal.DOOR_FR,116,46,138,60,now,mut);
            door(c,VehicleState.Signal.DOOR_RL,64,72,43,83,now,mut);
            door(c,VehicleState.Signal.DOOR_RR,116,72,137,83,now,mut);
            if(state.active(VehicleState.Signal.TRUNK,now))line(c,73,110,107,110,0xffffa657,6);
            else if(state.read(VehicleState.Signal.TRUNK,now)==null)label(c,"?",90,100,8,mut);
            lamp(c,62,24,71,30,VehicleState.Signal.LEFT_INDICATOR,now,0xffffbc4a,track,mut);
            lamp(c,109,24,118,30,VehicleState.Signal.RIGHT_INDICATOR,now,0xffffbc4a,track,mut);
            String footer=state.isDemo()?tr("DEMO")+" · "+known+"/10":openings?tr("Opening detected"):illumination?tr("Illumination"):known==0?tr("Status unavailable"):tr("Known")+" "+known+"/10";
            label(c,footer,90,124,9,openings?0xffffa657:mut);
        }c.restore();
    }
}
