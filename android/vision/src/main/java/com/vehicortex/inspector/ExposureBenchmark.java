package com.vehicortex.inspector;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/** New controlled exposure challenges with known pose, not measured camera conditions. */
final class ExposureBenchmark {
    static final int LOW=96,FINE=192;
    static final RigidMotion.Pose EXPECTED=new RigidMotion.Pose(6.25,-3.75,5.5);
    static int[] low(int[] image){
        int[] result=new int[LOW*LOW];
        for(int y=0;y<LOW;y++)for(int x=0;x<LOW;x++){
            int i=y*2*FINE+x*2;result[y*LOW+x]=(image[i]+image[i+1]+image[i+FINE]+image[i+FINE+1]+2)/4;
        }
        return result;
    }
    static int[] apply(int[] image,double gain,double offset){
        int[] result=new int[image.length];
        for(int i=0;i<result.length;i++)result[i]=(int)Math.round(Math.max(0,Math.min(255,image[i]*gain+offset)));
        return result;
    }
    private static String describe(MotionQuality.Result r,double ms){
        if(r==null)return String.format(Locale.US,"REJECT (%.1f ms)",ms);
        return String.format(Locale.US,"%s error %.2f px / %.2f° | gain %.2f offset %.1f | %.1f ms",
            r.method,Math.hypot(r.pose.x-EXPECTED.x,r.pose.y-EXPECTED.y),Math.abs(r.pose.yaw-EXPECTED.yaw),r.gain,r.offset,ms);
    }
    static String run(){
        int[] ref=RigidMotion.texture(FINE,FINE),a=low(ref);
        int[] clean=RigidMotion.syntheticView(ref,FINE,FINE,new RigidMotion.Pose(EXPECTED.x*2,EXPECTED.y*2,EXPECTED.yaw));
        int[] dim=apply(clean,.70,0),bright=apply(clean,1.30,0),contrast=apply(clean,.68,40),dimShift=apply(clean,.70,-18),brightShift=apply(clean,1.40,12);
        int[] clipped=apply(clean,2.5,80),flat=new int[clean.length],noise=new int[clean.length],occluded=dim.clone();
        Arrays.fill(flat,100);Random random=new Random(7129);
        for(int i=0;i<noise.length;i++){noise[i]=random.nextInt(256);if(i%FINE>=FINE/2)occluded[i]=35;}
        String[] labels={"clean","dim gain .70","bright gain 1.30","reduced contrast .68 +40","dim gain .70 -18","bright gain 1.40 +12","extreme clipping","flat","unrelated noise","dim half occluded"};
        int[][] cases={clean,dim,bright,contrast,dimShift,brightShift,clipped,flat,noise,occluded};
        StringBuilder out=new StringBuilder("SYNTHETIC EXPOSURE MATRIX • NOT LIVE\nKnown pose: +6.25/-3.75 low-scale px, +5.5°. Standard vs optional bounded gain/offset.\n");
        int validAccepted=0,adversarialAccepted=0;
        for(int i=0;i<cases.length;i++){
            if(Thread.currentThread().isInterrupted())throw new IllegalStateException("Cancelled");
            int[] b=low(cases[i]);long start=System.nanoTime();
            MotionQuality.Result standard=MotionQuality.estimate(a,b,LOW,LOW,12,ref,cases[i]);
            double s=(System.nanoTime()-start)/1e6;start=System.nanoTime();
            MotionQuality.Result experimental=ExposureMotion.estimate(a,b,LOW,LOW,12,ref,cases[i]);
            double e=(System.nanoTime()-start)/1e6;
            if(experimental!=null){if(i<6)validAccepted++;else adversarialAccepted++;}
            out.append(labels[i]).append(": standard ").append(describe(standard,s)).append("\n  experimental ").append(describe(experimental,e)).append('\n');
        }
        return out.append("Experimental accepted valid ").append(validAccepted).append("/6 | adversarial accepted ").append(adversarialAccepted)
            .append("/4. Synthetic observations only; not a camera accuracy or safety claim.\n").toString();
    }
}
