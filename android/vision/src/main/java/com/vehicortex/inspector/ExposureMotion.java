package com.vehicortex.inspector;

/** Experimental, opt-in gain/offset recovery. Geometry gates remain identical to the standard matcher. */
final class ExposureMotion {
    private static final double MIN_GAIN=.70,MAX_GAIN=1.65,MAX_OFFSET=75;
    static final class Correction {
        final double gain,offset;
        Correction(double gain,double offset){this.gain=gain;this.offset=offset;}
    }
    private static final class Moments {
        final double mean,sd;
        Moments(double mean,double sd){this.mean=mean;this.sd=sd;}
    }
    private static Moments center(int[] image,int w,int h){
        long sum=0,sq=0;int count=0;
        for(int y=h/4;y<h-h/4;y++)for(int x=w/4;x<w-w/4;x++){
            int v=image[y*w+x];sum+=v;sq+=(long)v*v;count++;
        }
        double mean=(double)sum/count,variance=(double)sq/count-mean*mean;
        return new Moments(mean,Math.sqrt(Math.max(0,variance)));
    }
    private static boolean valid(int[] pixels,int expected){
        if(pixels==null||pixels.length!=expected)return false;
        for(int v:pixels)if(v<0||v>255)return false;
        return true;
    }
    private static Correction correction(int[] a,int[] b,int w,int h){
        Moments ref=center(a,w,h),current=center(b,w,h);
        if(ref.sd<15||current.sd<15)return null;
        double gain=ref.sd/current.sd,offset=ref.mean-gain*current.mean;
        if(gain<MIN_GAIN||gain>MAX_GAIN||Math.abs(gain-1)<.12||Math.abs(offset)>MAX_OFFSET)return null;
        return new Correction(gain,offset);
    }
    private static int[] normalize(int[] input,int w,int h,Correction c){
        int[] out=new int[input.length];int clipped=0,n=0;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int i=y*w+x;double v=input[i]*c.gain+c.offset;
            if(x>=w/4&&x<w-w/4&&y>=h/4&&y<h-h/4){n++;if(v<0||v>255)clipped++;}
            out[i]=(int)Math.round(Math.max(0,Math.min(255,v)));
        }
        return clipped>n*.15?null:out;
    }
    static MotionQuality.Result estimate(int[] a,int[] b,int w,int h,int radius,int[] fineA,int[] fineB){
        if(w<20||h<20||w>128||h>128||radius<2||radius>12||
            !valid(a,w*h)||!valid(b,w*h)||!valid(fineA,4*w*h)||!valid(fineB,4*w*h))return null;
        MotionQuality.Result standard=MotionQuality.estimate(a,b,w,h,radius,fineA,fineB);
        if(standard!=null)return standard;
        Correction coarse=correction(a,b,w,h),fine=correction(fineA,fineB,w*2,h*2);
        if(coarse==null||fine==null||Math.abs(coarse.gain-fine.gain)>.12||Math.abs(coarse.offset-fine.offset)>10)return null;
        // Use one transform for both scales, not separately optimized image patches.
        int[] norm=normalize(b,w,h,fine),normFine=normalize(fineB,2*w,2*h,fine);
        if(norm==null||normFine==null)return null;
        MotionQuality.Result recovered=MotionQuality.estimateRaw(a,norm,w,h,radius,fineA,normFine);
        return recovered==null?null:recovered.corrected("GAIN_OFFSET",fine.gain,fine.offset);
    }
}
