package com.vehicortex.launcher;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;

/** Original schematic, not a vehicle model or a safety display. */
final class CockpitGraphic extends View {
    private final VehicleState state;
    private final VehicleState.Signal signal;
    private final boolean light;
    private final Paint p=new Paint(3);
    CockpitGraphic(Context c,VehicleState state,VehicleState.Signal signal,boolean light){
        super(c);this.state=state;this.signal=signal;this.light=light;
        setContentDescription(signal==null?"Vehicle status schematic; unknown signals are indicated by dashes":signal.label+" gauge");
    }
    private void color(int c){p.setStyle(Paint.Style.FILL);p.setColor(c);}
    private void line(Canvas c,float x,float y,float x2,float y2,int col,float w){color(col);p.setStrokeWidth(w);p.setStrokeCap(Paint.Cap.ROUND);c.drawLine(x,y,x2,y2,p);}
    private void box(Canvas c,float l,float t,float r,float b,float radius,int col){color(col);c.drawRoundRect(l,t,r,b,radius,radius,p);}
    private void label(Canvas c,String s,float x,float y,float size,int col){color(col);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);p.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));c.drawText(s,x,y,p);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float scale=Math.min(getWidth()/180f,getHeight()/125f);
        if(scale<=0)return;c.save();c.translate((getWidth()-180*scale)/2,(getHeight()-125*scale)/2);c.scale(scale,scale);
        long now=SystemClock.elapsedRealtime();int fg=light?0xff14263a:0xffedf5fa,mut=light?0xff465e73:0xffa2b4c6,track=light?0xffc6d5df:0xff344457,accent=light?0xff08776e:0xff64dfc7;
        if(signal!=null){
            RectF rect=new RectF(36,8,144,116);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);p.setColor(track);p.setStrokeCap(Paint.Cap.ROUND);c.drawArc(rect,140,260,false,p);
            VehicleState.Reading r=state.read(signal,now);double range=signal==VehicleState.Signal.RPM?6000:220;
            if(r!=null){p.setColor(accent);c.drawArc(rect,140,(float)(260*Math.min(1,r.value/range)),false,p);}
            for(int i=0;i<=10;i++){double a=Math.toRadians(140+i*26);line(c,90+46*(float)Math.cos(a),62+46*(float)Math.sin(a),90+50*(float)Math.cos(a),62+50*(float)Math.sin(a),mut,1);}
            label(c,r==null?"—":String.format(java.util.Locale.getDefault(),"%.0f",r.value),90,68,31,fg);label(c,signal.unit,90,84,12,mut);
            label(c,state.source(signal,now),90,112,10,mut);
        }else{
            boolean headlights=state.active(VehicleState.Signal.HEADLIGHTS,now);
            if(headlights){color(0x66f9e18e);Path beam=new Path();beam.moveTo(72,17);beam.lineTo(45,1);beam.lineTo(135,1);beam.lineTo(108,17);beam.close();c.drawPath(beam,p);}
            box(c,57,26,65,44,2,track);box(c,115,26,123,44,2,track);box(c,57,86,65,104,2,track);box(c,115,86,123,104,2,track);
            box(c,63,13,117,112,21,0xff46617b);box(c,69,31,111,48,6,0xff152638);box(c,69,79,111,96,6,0xff152638);box(c,70,50,110,77,5,0xff7291a7);
            box(c,68,17,80,23,3,headlights?0xffffed9b:track);box(c,100,17,112,23,3,headlights?0xffffed9b:track);
            boolean brake=state.active(VehicleState.Signal.BRAKE_LIGHT,now);
            box(c,68,102,80,108,3,brake?0xffff575d:track);box(c,100,102,112,108,3,brake?0xffff575d:track);
            if(state.active(VehicleState.Signal.REVERSE,now)){box(c,82,104,88,109,2,0xffeaffff);box(c,92,104,98,109,2,0xffeaffff);}
            if(state.active(VehicleState.Signal.DOOR_FL,now))line(c,64,46,42,60,0xffffa657,5);
            if(state.active(VehicleState.Signal.DOOR_FR,now))line(c,116,46,138,60,0xffffa657,5);
            if(state.active(VehicleState.Signal.DOOR_RL,now))line(c,64,72,43,83,0xffffa657,5);
            if(state.active(VehicleState.Signal.DOOR_RR,now))line(c,116,72,137,83,0xffffa657,5);
            if(state.active(VehicleState.Signal.TRUNK,now))line(c,73,110,107,110,0xffffa657,6);
            if(state.active(VehicleState.Signal.LEFT_INDICATOR,now))box(c,63,24,71,30,2,0xffffbc4a);
            if(state.active(VehicleState.Signal.RIGHT_INDICATOR,now))box(c,109,24,117,30,2,0xffffbc4a);
            label(c,state.source(VehicleState.Signal.HEADLIGHTS,now).equals("Unavailable")?"Status unavailable":state.source(VehicleState.Signal.HEADLIGHTS,now),90,124,10,mut);
        }c.restore();
    }
}
