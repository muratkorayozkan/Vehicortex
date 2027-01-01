package com.vehicortex.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Small original line icons, scaled to the dock's density-independent bounds. */
final class DockIcon extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String icon;
    DockIcon(Context c,String icon,int color){super(c);this.icon=icon;p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    private void line(Canvas c,float... pts){Path a=new Path();a.moveTo(pts[0],pts[1]);for(int i=2;i<pts.length;i+=2)a.lineTo(pts[i],pts[i+1]);c.drawPath(a,p);}
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);c.save();c.scale(getWidth()/24f,getHeight()/24f);
        switch(icon){
            case "apps":for(int x=3;x<=15;x+=6)for(int y=3;y<=15;y+=6)c.drawRoundRect(x,y,x+4,y+4,1,1,p);break;
            case "navigation":line(c,4,11,21,3,13,20,11,13,4,11);break;
            case "media":c.drawCircle(12,12,9,p);line(c,10,8,16,12,10,16,10,8);break;
            case "radio":c.drawRoundRect(3,8,21,21,3,3,p);line(c,5,8,17,3);c.drawCircle(8,14.5f,2,p);line(c,13,12,18,12);line(c,13,16,18,16);break;
            case "camera":c.drawRoundRect(3,6,21,20,3,3,p);line(c,8,6,10,3,14,3,16,6);c.drawCircle(12,13,4,p);break;
            case "assistant":c.drawRoundRect(4,6,20,19,4,4,p);line(c,12,3,12,6);c.drawCircle(9,12,1,p);c.drawCircle(15,12,1,p);line(c,9,16,15,16);break;
            case "inspector":c.drawCircle(10,10,6,p);line(c,14,14,21,21);line(c,7,10,9,12,13,8);break;
            default:c.drawCircle(12,12,6,p);c.drawCircle(12,12,2,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;line(c,12+6*(float)Math.cos(a),12+6*(float)Math.sin(a),12+10*(float)Math.cos(a),12+10*(float)Math.sin(a));}
        }c.restore();
    }
}
