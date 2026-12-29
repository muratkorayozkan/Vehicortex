package com.vehicortex.inspector;

import java.util.Arrays;

/** Experimental one-coefficient centered division model, normalized by half image diagonal.
 * This is not a full intrinsic camera calibration. */
final class LensModel {
    static final int LINES=6, TRAIN=4, MAX_SIDE=1600;
    static final double LIMIT=0.35;
    static final class Fit {
        final double k,trainBefore,trainAfter,testBefore,testAfter;
        final String reason;
        Fit(double k,double a,double b,double c,double d,String reason){
            this.k=k;trainBefore=a;trainAfter=b;testBefore=c;testAfter=d;this.reason=reason;
        }
        boolean accepted(){return reason==null;}
    }
    private static boolean finite(double v){return !Double.isNaN(v)&&!Double.isInfinite(v);}
    static boolean validK(double k){return finite(k)&&Math.abs(k)<=LIMIT;}
    static double radius(int w,int h){return Math.hypot(w-1.0,h-1.0)/2;}
    /** Distorted normalized coordinate -> rectified coordinate. */
    static double[] correct(double x,double y,double k){
        double scale=1/(1+k*(x*x+y*y));return new double[]{x*scale,y*scale};
    }
    /** Inverse radial mapping on the monotonic branch. */
    static double inverseScale(double r2,double k){
        double d=1-4*k*r2;
        return d>=0?2/(1+Math.sqrt(d)):Double.NaN;
    }
    static double crop(double k){return k>0?1/(1+k):1;}
    /** Normalize pixel points with equal x/y scale, centered at image center. */
    static double[] normalized(double[] pixel,int w,int h){
        if(pixel==null||pixel.length!=LINES*6||w<2||h<2||w>MAX_SIDE||h>MAX_SIDE)return null;
        double[] out=new double[pixel.length];double r=radius(w,h);
        for(int i=0;i<pixel.length;i++){
            double v=pixel[i],max=i%2==0?w-1:h-1;
            if(!finite(v)||v<0||v>max)return null;
            out[i]=(v-max/2)/r;
        }
        return out;
    }
    private static double residual(double[] p,int index,double k){
        int i=index*6;
        double[] a=correct(p[i],p[i+1],k),b=correct(p[i+2],p[i+3],k),c=correct(p[i+4],p[i+5],k);
        double dx=c[0]-a[0],dy=c[1]-a[1],len=Math.hypot(dx,dy);
        if(len<0.1)return Double.POSITIVE_INFINITY;
        return Math.abs((b[0]-a[0])*dy-(b[1]-a[1])*dx)/len;
    }
    private static double rms(double[] p,int from,int to,double k){
        double s=0;for(int i=from;i<to;i++){double e=residual(p,i,k);s+=e*e;}return Math.sqrt(s/(to-from));
    }
    private static boolean geometry(double[] p,int from,int to){
        double[] dxs=new double[to-from],dys=new double[to-from];
        for(int i=from;i<to;i++){
            int a=i*6;double x=p[a],y=p[a+1],dx=p[a+4]-x,dy=p[a+5]-y;
            double len=Math.hypot(dx,dy);
            if(len<0.45)return false;
            double t=((p[a+2]-x)*dx+(p[a+3]-y)*dy)/(len*len);
            if(t<0.18||t>0.82||Math.abs(x*dy-y*dx)/len<0.12||residual(p,i,0)>0.20)return false;
            dxs[i-from]=dx/len;dys[i-from]=dy/len;
        }
        for(int i=0;i<dxs.length;i++)for(int j=i+1;j<dxs.length;j++)
            if(Math.abs(dxs[i]*dys[j]-dxs[j]*dys[i])>0.45)return true;
        return false;
    }
    /** First four lines train; two separately marked lines validate. Each has end/middle/end. */
    static Fit fit(double[] pixel,int w,int h){
        double[] p=normalized(pixel,w,h);
        if(p==null||!geometry(p,0,TRAIN)||!geometry(p,TRAIN,LINES))
            return new Fit(0,0,0,0,0,"Use six long off-center straight grid lines, with two directions in each group.");
        double a=rms(p,0,TRAIN,0),c=rms(p,TRAIN,LINES,0),best=Double.POSITIVE_INFINITY,k=0;
        // 0.002 then local 0.0001 sweep; holdout lines are never used to select k.
        for(int i=-175;i<=175;i++){
            double candidate=i/500.0,error=rms(p,0,TRAIN,candidate);
            if(error<best){best=error;k=candidate;}
        }
        double seed=k;
        for(int j=-20;j<=20;j++){
            double candidate=seed+j/10000.0;if(!validK(candidate))continue;
            double error=rms(p,0,TRAIN,candidate);if(error<best){best=error;k=candidate;}
        }
        double d=rms(p,TRAIN,LINES,k);String reason=null;
        if(Math.abs(k)>=LIMIT-0.003)reason="Estimated distortion reached the model bound.";
        else if(rms(p,0,TRAIN,Math.max(-LIMIT,k-0.06))-best<0.0006||
                rms(p,0,TRAIN,Math.min(LIMIT,k+0.06))-best<0.0006)reason="Distortion is weakly constrained; use longer peripheral lines.";
        else if(best>0.007||d>0.007)reason="Line residual is too large; check clicks, target flatness or lens model.";
        else if(d>c+0.0015||(c>0.007&&d>0.70*c))reason="Held-out lines did not improve; correction rejected.";
        return new Fit(k,a,best,c,d,reason);
    }
    /** Safe same-size output, cropped around center for positive k to avoid invented border pixels. */
    static int[] rectify(int[] src,int w,int h,double k){
        if(w<2||h<2||w>MAX_SIDE||h>MAX_SIDE||src==null||src.length!=w*h||!validK(k))
            throw new IllegalArgumentException("Invalid image or lens profile");
        if(k==0)return src.clone();
        int[] out=new int[src.length];double ox=(w-1)/2.0,oy=(h-1)/2.0,r=radius(w,h),crop=crop(k);
        for(int y=0;y<h;y++){
            if(Thread.currentThread().isInterrupted())throw new IllegalStateException("Interrupted");
            for(int x=0;x<w;x++){
                double ux=(x-ox)/r*crop,uy=(y-oy)/r*crop,s=inverseScale(ux*ux+uy*uy,k);
                double sx=ux*s*r+ox,sy=uy*s*r+oy;
                // Only tiny roundoff may exceed bounds with the conservative crop.
                if(!finite(s)||sx<-1e-6||sx>w-1+1e-6||sy<-1e-6||sy>h-1+1e-6)throw new IllegalStateException("Invalid remap");
                out[y*w+x]=bilinear(src,w,h,Math.max(0,Math.min(w-1,sx)),Math.max(0,Math.min(h-1,sy)));
            }
        }
        return out;
    }
    private static int bilinear(int[] a,int w,int h,double x,double y){
        int ix=(int)x,iy=(int)y,jx=Math.min(ix+1,w-1),jy=Math.min(iy+1,h-1);
        double fx=x-ix,fy=y-iy;
        int a0=a[iy*w+ix],a1=a[iy*w+jx],a2=a[jy*w+ix],a3=a[jy*w+jx],v=0;
        for(int shift=0;shift<=24;shift+=8){
            int z=(int)Math.round((1-fy)*((1-fx)*((a0>>>shift)&255)+fx*((a1>>>shift)&255))
                              +fy*((1-fx)*((a2>>>shift)&255)+fx*((a3>>>shift)&255)));
            v|=z<<shift;
        }
        return v;
    }
    /** Synthetic known checkerboard lines (ideal end/middle/end, then lens-distorted). */
    static double[] demoPoints(int w,int h,double k){
        double[] ideal={-.6,-.4,0,-.4,.6,-.4, -.6,.4,0,.4,.6,.4,
                        -.5,-.4,-.5,0,-.5,.4, .5,-.4,.5,0,.5,.4,
                        -.6,.3,0,.3,.6,.3, -.3,-.4,-.3,0,-.3,.4};
        double r=radius(w,h);double[] out=Arrays.copyOf(ideal,ideal.length);
        for(int i=0;i<out.length;i+=2){
            double x=ideal[i],y=ideal[i+1],s=inverseScale(x*x+y*y,k);
            out[i]=x*s*r+(w-1)/2.0;out[i+1]=y*s*r+(h-1)/2.0;
        }
        return out;
    }
}
