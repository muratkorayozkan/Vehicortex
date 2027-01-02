package com.vehicortex.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Decorative street texture only. Never draw a simulated position or route. */
final class StreetPattern extends Drawable {
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path streets = new Path();

    StreetPattern(boolean light) {
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(1.4f);
        int rgb = light ? 0x00385668 : 0x00b5c8d2;
        ink.setShader(new LinearGradient(100,0,420,0,rgb,rgb|0x47000000,Shader.TileMode.CLAMP));
        for(int i=0;i<10;i++){
            int x=100+i*38;
            streets.moveTo(x,-10);
            streets.cubicTo(x+65,70,x-92,120,x-50,220);
        }
        for(int i=0;i<7;i++){
            int y=i*39;
            streets.moveTo(0,y);
            streets.cubicTo(160,y+65,285,y-95,440,y-52);
        }
        streets.moveTo(130,210);
        streets.cubicTo(340,165,232,8,430,20);
    }

    @Override public void draw(Canvas canvas){
        Rect b=getBounds();
        canvas.save();
        canvas.clipRect(b);
        canvas.translate(b.left,b.top);
        canvas.scale(b.width()/420f,b.height()/200f);
        canvas.drawPath(streets,ink);
        canvas.restore();
    }
    @Override public void setAlpha(int alpha){ink.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){ink.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
