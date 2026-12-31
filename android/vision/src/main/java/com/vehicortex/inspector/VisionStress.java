package com.vehicortex.inspector;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/** Controlled synthetic challenge matrix. Reports observations, not a real-world accuracy claim. */
final class VisionStress {
    private static final int SIDE=192,LOW=96;
    private static int[] low(int[] input){
        int[] out=new int[LOW*LOW];
        for(int y=0;y<LOW;y++)for(int x=0;x<LOW;x++){
            int i=y*2*SIDE+x*2;out[y*LOW+x]=(input[i]+input[i+1]+input[i+SIDE]+input[i+SIDE+1]+2)/4;
        }
        return out;
    }
    private static int clamp(int v){return Math.max(0,Math.min(255,v));}
    static String run(){
        int[] reference=RigidMotion.texture(SIDE,SIDE);
        RigidMotion.Pose expected=new RigidMotion.Pose(6.25,-3.75,5.5);
        int[] clean=RigidMotion.syntheticView(reference,SIDE,SIDE,new RigidMotion.Pose(expected.x*2,expected.y*2,expected.yaw));
        int[] light=clean.clone(),noise=clean.clone(),occluded=clean.clone(),flat=new int[clean.length],unrelated=new int[clean.length];
        Random random=new Random(6401);
        Arrays.fill(flat,128);
        for(int i=0;i<clean.length;i++){
            light[i]=clamp(clean[i]+32);noise[i]=clamp(clean[i]+random.nextInt(31)-15);
            if(i%SIDE>=SIDE/2)occluded[i]=35;
            unrelated[i]=random.nextInt(256);
        }
        String[] names={"clean fractional","brightness +32","noise +/-15","half occluded","flat","unrelated noise"};
        int[][] images={clean,light,noise,occluded,flat,unrelated};
        StringBuilder out=new StringBuilder("SYNTHETIC ONLY • NOT LIVE\nKnown transform: +6.25/-3.75 low-scale px, +5.5 deg.\nCompare integer seed with spatially verified refinement.\n");
        int[] seedReference=low(reference);
        for(int i=0;i<images.length;i++){
            if(Thread.currentThread().isInterrupted())throw new IllegalStateException("Cancelled");
            int[] seedCurrent=low(images[i]);
            long start=System.nanoTime();RigidMotion.Match seed=RigidMotion.estimate(seedReference,seedCurrent,LOW,LOW,12);
            double seedMs=(System.nanoTime()-start)/1e6;
            start=System.nanoTime();MotionQuality.Result verified=MotionQuality.estimate(seedReference,seedCurrent,LOW,LOW,12,reference,images[i]);
            double ms=(System.nanoTime()-start)/1e6;
            out.append(String.format(Locale.US,"%s [%s]%n  seed: %s (%.1f ms)%n  verified: %s (%.1f ms)%n",
                    names[i],i<3?"valid transform":"adversarial/reject preferred",describe(seed==null?null:seed.pose,expected),seedMs,
                    describe(verified==null?null:verified.pose,expected),ms));
        }
        return out.append("Runtime-specific timings; no physical uncertainty, accuracy or safety claim.\n").toString();
    }
    private static String describe(RigidMotion.Pose pose,RigidMotion.Pose expected){
        if(pose==null)return "REJECT";
        return String.format(Locale.US,"ACCEPT, error %.2f low-scale px / %.2f deg",Math.hypot(pose.x-expected.x,pose.y-expected.y),Math.abs(pose.yaw-expected.yaw));
    }
}
