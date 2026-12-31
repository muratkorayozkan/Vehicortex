package com.vehicortex.inspector;

/** Pure Java helpers for the offline image laboratory. */
final class VisionMath {
    static boolean clockwiseConvex(float[] p){
        if(p==null||p.length!=8)return false;
        double area=0;
        for(int i=0;i<4;i++){
            int j=(i+1)%4,k=(i+2)%4;
            double ax=p[2*j]-p[2*i],ay=p[2*j+1]-p[2*i+1];
            double bx=p[2*k]-p[2*j],by=p[2*k+1]-p[2*j+1],z=ax*by-ay*bx;
            if(Double.isNaN(z)||Double.isInfinite(z)||z<16)return false;
            area+=z;
        }
        return area>100;
    }

    static final class Shift {
        final int dx,dy;
        final double meanError,ambiguityGap;
        Shift(int dx,int dy,double error,double gap){this.dx=dx;this.dy=dy;meanError=error;ambiguityGap=gap;}
    }
    /**
     * Bounded translation-only comparison over the same central current patch.
     * Return null for flat, ambiguous or poor matches. Pixels are unsigned luma
     * in [0,255]. A positive dx places the current tile to the right of the previous.
     * No rotation, scale, lens, timing or real vehicle position is inferred.
     */
    static Shift estimate(int[] previous,int[] current,int width,int height,int radius){
        if(previous==null||current==null||width<20||height<20||width>256||height>256||
                previous.length!=width*height||current.length!=width*height||radius<1||radius>32||
                width-2*radius<12||height-2*radius<12)return null;
        int n=0;double sum=0,sq=0;
        for(int y=radius;y<height-radius;y+=2)for(int x=radius;x<width-radius;x+=2){
            int v=current[y*width+x];sum+=v;sq+=(double)v*v;n++;
        }
        if(sq/n-(sum/n)*(sum/n)<100)return null;
        int side=2*radius+1,bx=0,by=0;
        double[] scores=new double[side*side];double best=Double.POSITIVE_INFINITY;
        for(int dy=-radius;dy<=radius;dy++)for(int dx=-radius;dx<=radius;dx++){
            long error=0;
            for(int y=radius;y<height-radius;y+=2)for(int x=radius;x<width-radius;x+=2)
                error+=Math.abs(previous[(y+dy)*width+x+dx]-current[y*width+x]);
            double score=(double)error/n;
            scores[(dy+radius)*side+dx+radius]=score;
            if(score<best){best=score;bx=dx;by=dy;}
        }
        double second=Double.POSITIVE_INFINITY;
        for(int dy=-radius;dy<=radius;dy++)for(int dx=-radius;dx<=radius;dx++){
            if(Math.max(Math.abs(dx-bx),Math.abs(dy-by))<=1)continue;
            second=Math.min(second,scores[(dy+radius)*side+dx+radius]);
        }
        double gap=second-best;
        if(best>22||gap<3||Math.abs(bx)==radius||Math.abs(by)==radius)return null;
        return new Shift(bx,by,best,gap);
    }
}
