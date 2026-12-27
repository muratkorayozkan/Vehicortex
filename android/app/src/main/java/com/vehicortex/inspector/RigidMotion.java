package com.vehicortex.inspector;

/** Bounded offline image registration. Coordinates are image pixels, not vehicle odometry. */
final class RigidMotion {
    static final class Pose {
        final double x,y,yaw;
        Pose(double x,double y,double yaw){this.x=x;this.y=y;this.yaw=yaw;}
        Pose compose(Pose local){
            double c=Math.cos(Math.toRadians(yaw)),s=Math.sin(Math.toRadians(yaw));
            double a=(yaw+local.yaw)%360;if(a>180)a-=360;if(a<=-180)a+=360;
            return new Pose(x+c*local.x-s*local.y,y+s*local.x+c*local.y,a);
        }
    }
    static final class Match {
        final Pose pose; final double error,gap;
        Match(Pose pose,double error,double gap){this.pose=pose;this.error=error;this.gap=gap;}
    }
    private static final int MAX_SIZE=128,MAX_SHIFT=12,MAX_YAW=12;
    private static final class Candidate {
        final int dx,dy,yaw; final double error;
        Candidate(int dx,int dy,int yaw,double error){this.dx=dx;this.dy=dy;this.yaw=yaw;this.error=error;}
    }
    /** Current image is placed at (dx,dy,yaw) in the previous image coordinate system. */
    static Match estimate(int[] previous,int[] current,int w,int h,int radius){
        if(previous==null||current==null||w<20||h<20||w>MAX_SIZE||h>MAX_SIZE||
                previous.length!=w*h||current.length!=w*h||radius<2||radius>MAX_SHIFT)return null;
        // Use the same central ROI for all candidates to avoid rewarding low overlap.
        int margin=radius+(int)Math.ceil(Math.hypot(w/2.0,h/2.0)*Math.sin(Math.toRadians(MAX_YAW)))+2;
        int x0=margin,y0=margin,x1=w-margin,y1=h-margin;
        if(x1-x0<12||y1-y0<12)return null;
        int n=0;double sum=0,sq=0;
        for(int y=y0;y<y1;y+=2)for(int x=x0;x<x1;x+=2){int v=current[y*w+x];sum+=v;sq+=(double)v*v;n++;}
        if(n<36||sq/n-(sum/n)*(sum/n)<100)return null;
        java.util.ArrayList<Candidate> coarse=new java.util.ArrayList<>();
        Candidate best=null;
        for(int yaw=-MAX_YAW;yaw<=MAX_YAW;yaw+=2)for(int dy=-radius;dy<=radius;dy+=2)for(int dx=-radius;dx<=radius;dx+=2){
            Candidate c=new Candidate(dx,dy,yaw,error(previous,current,w,h,x0,y0,x1,y1,dx,dy,yaw));
            coarse.add(c);if(best==null||c.error<best.error)best=c;
        }
        if(best==null)return null;
        Candidate seed=best;
        for(int yaw=Math.max(-MAX_YAW,seed.yaw-2);yaw<=Math.min(MAX_YAW,seed.yaw+2);yaw++)
            for(int dy=Math.max(-radius,seed.dy-2);dy<=Math.min(radius,seed.dy+2);dy++)
                for(int dx=Math.max(-radius,seed.dx-2);dx<=Math.min(radius,seed.dx+2);dx++){
                    Candidate c=new Candidate(dx,dy,yaw,error(previous,current,w,h,x0,y0,x1,y1,dx,dy,yaw));
                    if(c.error<best.error)best=c;
                }
        double second=Double.POSITIVE_INFINITY;
        for(Candidate c:coarse){
            if(Math.abs(c.dx-best.dx)<=2&&Math.abs(c.dy-best.dy)<=2&&Math.abs(c.yaw-best.yaw)<=4)continue;
            second=Math.min(second,c.error);
        }
        double gap=second-best.error;
        if(best.error>22||gap<2.5||Math.abs(best.dx)>=radius||Math.abs(best.dy)>=radius||Math.abs(best.yaw)>=MAX_YAW)return null;
        return new Match(new Pose(best.dx,best.dy,best.yaw),best.error,gap);
    }
    private static double error(int[] a,int[] b,int w,int h,int x0,int y0,int x1,int y1,int dx,int dy,int yaw){
        double cx=(w-1)/2.0,cy=(h-1)/2.0,c=Math.cos(Math.toRadians(yaw)),s=Math.sin(Math.toRadians(yaw));
        double error=0;int n=0;
        for(int y=y0;y<y1;y+=3)for(int x=x0;x<x1;x+=3){
            double px=c*(x-cx)-s*(y-cy)+cx+dx,py=s*(x-cx)+c*(y-cy)+cy+dy;
            error+=Math.abs(sample(a,w,h,px,py)-b[y*w+x]);n++;
        }
        return error/n;
    }
    static int sample(int[] data,int w,int h,double x,double y){
        if(x<0||y<0||x>=w-1||y>=h-1)return 0;
        int ix=(int)x,iy=(int)y,i=iy*w+ix;double fx=x-ix,fy=y-iy;
        return (int)Math.round((1-fy)*((1-fx)*data[i]+fx*data[i+1])+fy*((1-fx)*data[i+w]+fx*data[i+w+1]));
    }
    // Deterministic textured synthetic input; no captured vehicle imagery.
    static int[] texture(int w,int h){
        int[] data=new int[w*h];java.util.Random r=new java.util.Random(173);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            double v=125+37*Math.sin(x*0.31+y*0.13)+33*Math.sin(y*0.47-x*0.16)
                +29*Math.cos((x+y)*0.09)+r.nextInt(49)-24;
            data[y*w+x]=(int)Math.max(0,Math.min(255,v));
        }return data;
    }
    static int[] syntheticView(int[] previous,int w,int h,Pose pose){
        int[] data=new int[w*h];double cx=(w-1)/2.0,cy=(h-1)/2.0,c=Math.cos(Math.toRadians(pose.yaw)),s=Math.sin(Math.toRadians(pose.yaw));
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)data[y*w+x]=sample(previous,w,h,c*(x-cx)-s*(y-cy)+cx+pose.x,s*(x-cx)+c*(y-cy)+cy+pose.y);
        return data;
    }
}
