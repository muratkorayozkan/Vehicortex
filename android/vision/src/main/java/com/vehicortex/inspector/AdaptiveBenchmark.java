package com.vehicortex.inspector;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/** Controlled challenging motion, minor viewpoint variation and rejection cases. */
final class AdaptiveBenchmark {
    static final int SIDE=192;
    static final class Challenge {
        final String name;final int[] image;final double x,y,yaw;final boolean valid;
        Challenge(String name,int[] image,double x,double y,double yaw,boolean valid){this.name=name;this.image=image;this.x=x;this.y=y;this.yaw=yaw;this.valid=valid;}
    }
    // Viewpoint perturbation around image center. This is a synthetic challenge,
    // not a calibrated model of a particular camera or a physical road.
    static int[] view(int[] ref,double dx,double dy,double yaw,double scale,double projective){
        int[] b=new int[ref.length];double c=Math.cos(Math.toRadians(yaw)),s=Math.sin(Math.toRadians(yaw)),center=(SIDE-1)/2.0;
        for(int y=0;y<SIDE;y++)for(int x=0;x<SIDE;x++){
            double u=x-center,v=y-center,d=1+projective*v;
            b[y*SIDE+x]=RigidMotion.sample(ref,SIDE,SIDE,center+dx+scale*(c*u-s*v)/d,center+dy+scale*(s*u+c*v)/d);
        }return b;
    }
    static Challenge[] challenges(int[] ref){
        int[] half=view(ref,36,-24,14,1,0),flat=new int[ref.length],noise=new int[ref.length],repeat=new int[ref.length];
        Arrays.fill(flat,100);Random random=new Random(871);
        for(int i=0;i<ref.length;i++){if(i%SIDE>=SIDE/2)half[i]=35;noise[i]=random.nextInt(256);repeat[i]=((i%SIDE/8+i/SIDE/8)%2)*180+30;}
        return new Challenge[]{
            new Challenge("wide translation",view(ref,45,0,0,1,0),45,0,0,true),
            new Challenge("wide turn",view(ref,0,0,18,1,0),0,0,18,true),
            new Challenge("combined translation/yaw",view(ref,36,-24,14,1,0),36,-24,14,true),
            new Challenge("small scale change",view(ref,20,-10,8,1.02,0),20,-10,8,true),
            new Challenge("small perspective change",view(ref,20,-10,8,1,.00025),20,-10,8,true),
            new Challenge("half occluded",half,0,0,0,false),new Challenge("flat",flat,0,0,0,false),
            new Challenge("unrelated noise",noise,0,0,0,false),new Challenge("unrelated repeated grid",repeat,0,0,0,false),
            new Challenge("excessive translation",view(ref,70,0,0,1,0),0,0,0,false),
            new Challenge("large scale change",view(ref,20,-10,8,1.18,0),0,0,0,false),
            new Challenge("strong perspective change",view(ref,20,-10,8,1,.003),0,0,0,false)
        };
    }
    static String run(){
        int[] ref=RigidMotion.texture(SIDE,SIDE);int validAccepted=0,invalidAccepted=0,validCount=0,invalidCount=0;
        StringBuilder report=new StringBuilder("SYNTHETIC FEATURE FALLBACK • NOT LIVE\nFine grid 192×192; error at fine-grid scale, not metric. Minor viewpoint changes approximate a rigid placement only.\n");
        for(Challenge c:challenges(ref)){
            long start=System.nanoTime();AdaptiveMotion.Outcome result=AdaptiveMotion.features(ref,c.image,SIDE,SIDE,false);
            if(c.valid){validCount++;if(result.motion!=null)validAccepted++;}else{invalidCount++;if(result.motion!=null)invalidAccepted++;}
            report.append(c.name).append(": ").append(result.motion==null?"REJECT":"ACCEPT");
            if(result.motion!=null&&c.valid)report.append(String.format(Locale.US," error %.2f px / %.2f°",Math.hypot(result.motion.pose.x*2-c.x,result.motion.pose.y*2-c.y),Math.abs(result.motion.pose.yaw-c.yaw)));
            report.append(String.format(Locale.US," | %.1f ms | %s%n",(System.nanoTime()-start)/1e6,result.detail));
        }
        return report.append("Accepted valid ").append(validAccepted).append('/').append(validCount).append(" | adversarial accepted ").append(invalidAccepted).append('/').append(invalidCount).append("\nNo physical accuracy or live-camera claim.").toString();
    }
}
