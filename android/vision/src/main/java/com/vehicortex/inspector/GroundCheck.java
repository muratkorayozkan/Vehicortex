package com.vehicortex.inspector;
import java.util.List;
import java.util.Locale;

/** Independent, user-measured points; never uses fit corners as test points. */
final class GroundCheck {
    static final int MAX_POINTS=12, MIN_POINTS=3;
    static final class Point {
        final double px,py,x,y;
        Point(double px,double py,double x,double y){this.px=px;this.py=py;this.x=x;this.y=y;}
    }
    static final class Result{
        final int count;final double rms,max;final String report;
        Result(int count,double rms,double max,String report){this.count=count;this.rms=rms;this.max=max;this.report=report;}
    }
    static void validate(float[] quad,double width,double depth,Point p,List<Point> previous){
        if(quad==null||quad.length!=8||!VisionMath.clockwiseConvex(quad)||!GroundPlane.finite(width)||!GroundPlane.finite(depth)||width<1||width>6||depth<1||depth>6
                ||p==null||!GroundPlane.finite(p.px)||!GroundPlane.finite(p.py)||!GroundPlane.finite(p.x)||!GroundPlane.finite(p.y)
                ||p.x<=0||p.x>=width||p.y<=0||p.y>=depth||previous.size()>=MAX_POINTS)throw new IllegalArgumentException("Use independent interior points within measured plane");
        for(int i=0;i<4;i++){
            int j=(i+1)%4;double ax=quad[2*i],ay=quad[2*i+1],bx=quad[2*j],by=quad[2*j+1];
            double cross=(bx-ax)*(p.py-ay)-(by-ay)*(p.px-ax);
            if(cross<=0||Math.hypot(p.px-ax,p.py-ay)<5)throw new IllegalArgumentException("Point outside or too close to fitting corner");
        }
        for(Point q:previous)if(Math.hypot(q.px-p.px,q.py-p.py)<5||Math.hypot(q.x-p.x,q.y-p.y)<0.03)throw new IllegalArgumentException("Choose a distinct independent point");
    }
    static Result evaluate(float[] quad,double width,double depth,List<Point> samples){
        if(samples==null||samples.size()<MIN_POINTS||samples.size()>MAX_POINTS)throw new IllegalArgumentException("Use 3–12 independent points");
        java.util.ArrayList<Point> prev=new java.util.ArrayList<>();
        for(Point point:samples){validate(quad,width,depth,point,prev);prev.add(point);}
        float w=(float)(width*GroundPlane.PIXELS_PER_METRE),d=(float)(depth*GroundPlane.PIXELS_PER_METRE);
        double[] h=GroundPlane.homography(quad,new float[]{0,0,w,0,w,d,0,d});
        if(h==null)throw new IllegalArgumentException("Degenerate calibration");
        double sum=0,max=0;StringBuilder report=new StringBuilder("OFFLINE GROUND CHECK — NOT LIVE\nIndependent user-entered references, not a certification.\n");
        report.append(String.format(Locale.US,"Measured rectangle %.3f x %.3f m; origin TL, +x right, +y down on selected plane.%n",width,depth));
        int n=0;for(Point p:samples){
            double[] proj=GroundPlane.project(h,p.px,p.py);
            if(proj==null||!GroundPlane.finite(proj[0])||!GroundPlane.finite(proj[1]))throw new IllegalArgumentException("Invalid projection");
            proj[0]/=GroundPlane.PIXELS_PER_METRE;proj[1]/=GroundPlane.PIXELS_PER_METRE;
            double error=Math.hypot(proj[0]-p.x,proj[1]-p.y);sum+=error*error;max=Math.max(max,error);
            report.append(String.format(Locale.US,"%d: reference %.3f, %.3f m | estimated %.3f, %.3f m | error %.1f mm%n",++n,p.x,p.y,proj[0],proj[1],error*1000));
        }
        double rms=Math.sqrt(sum/n);report.append(String.format(Locale.US,"Points %d | RMS %.1f mm | max %.1f mm%nNo automatic pass threshold; independently verify camera, plane and measurement accuracy.%n",n,rms*1000,max*1000));
        return new Result(n,rms,max,report.toString());
    }
}
