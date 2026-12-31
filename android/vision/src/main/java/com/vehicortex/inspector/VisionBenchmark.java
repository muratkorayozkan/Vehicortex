package com.vehicortex.inspector;

import java.util.*;

/** Deterministic five-frame textured plane with known small rigid camera moves. */
final class VisionBenchmark {
    static final int FINE=192,LOW=96,FULL=384,COUNT=5;
    static final class Frame {
        final int[] fine;final RigidMotion.Pose estimated;
        Frame(int[] fine,RigidMotion.Pose pose){this.fine=fine;estimated=pose;}
    }
    static final class Result {
        final List<Frame> frames;final double maxErrorPx,maxYawError;final String report;
        Result(List<Frame> frames,double error,double yaw,String report){this.frames=Collections.unmodifiableList(new ArrayList<>(frames));maxErrorPx=error;maxYawError=yaw;this.report=report;}
    }
    private static int[] image(int[] world,int size,RigidMotion.Pose pose){
        int[] frame=new int[FINE*FINE];double c=Math.cos(Math.toRadians(pose.yaw)),s=Math.sin(Math.toRadians(pose.yaw)),center=(FINE-1)/2.0,origin=(size-1)/2.0;
        for(int y=0;y<FINE;y++)for(int x=0;x<FINE;x++){
            double dx=x-center,dy=y-center;
            frame[y*FINE+x]=RigidMotion.sample(world,size,size,origin+pose.x+(c*dx-s*dy)/2,origin+pose.y+(s*dx+c*dy)/2);
        }return frame;
    }
    private static int[] low(int[] fine){
        int[] out=new int[LOW*LOW];for(int y=0;y<LOW;y++)for(int x=0;x<LOW;x++){
            int i=2*y*FINE+2*x;out[y*LOW+x]=(fine[i]+fine[i+1]+fine[i+FINE]+fine[i+FINE+1]+2)/4;
        }return out;
    }
    static Result run(){
        int[] world=RigidMotion.texture(FINE,FINE);RigidMotion.Pose expected=new RigidMotion.Pose(0,0,0),estimated=expected;
        RigidMotion.Pose[] moves={new RigidMotion.Pose(5.25,-3.75,4.5),new RigidMotion.Pose(4.25,2.25,-3.5),new RigidMotion.Pose(-3.5,4,-2.5),new RigidMotion.Pose(2,-2,3)};
        int[] prior=image(world,FINE,expected),priorLow=low(prior);List<Frame> frames=new ArrayList<>();frames.add(new Frame(prior,estimated));
        double maxError=0,maxYaw=0;long totalStart=System.nanoTime();StringBuilder report=new StringBuilder("SYNTHETIC SEQUENCE • NOT LIVE\nFive views of one generated flat texture; known rigid transforms, not real camera data.\nCoordinates at 384×384 full warp scale.\nFrame 1: anchor\n");
        for(int index=0;index<moves.length;index++){
            if(Thread.currentThread().isInterrupted())break;
            expected=expected.compose(moves[index]);int[] next=image(world,FINE,expected),nextLow=low(next);
            long start=System.nanoTime();MotionQuality.Result matched=MotionQuality.estimate(priorLow,nextLow,LOW,LOW,12,prior,next);double ms=(System.nanoTime()-start)/1e6;
            if(matched==null){report.append(String.format(Locale.US,"Frame %d: rejected | %.2f ms%n",index+2,ms));break;}
            estimated=estimated.compose(matched.pose);
            double error=4*Math.hypot(estimated.x-expected.x,estimated.y-expected.y),yawError=Math.abs((estimated.yaw-expected.yaw+540)%360-180);
            maxError=Math.max(maxError,error);maxYaw=Math.max(maxYaw,yawError);
            report.append(String.format(Locale.US,"Frame %d: expected %.2f/%.2f px/%.2f° | estimated %.2f/%.2f px/%.2f° | error %.2f px/%.2f° | %.2f ms | agreement %.1f%% | %d/9 regions%n",index+2,4*expected.x,4*expected.y,expected.yaw,4*estimated.x,4*estimated.y,estimated.yaw,error,yawError,ms,100*matched.inliers,matched.regions));
            frames.add(new Frame(next,new RigidMotion.Pose(4*estimated.x,4*estimated.y,estimated.yaw)));prior=next;priorLow=nextLow;
        }
        report.append(String.format(Locale.US,"Placed %d/%d | max cumulative position error %.2f px | max yaw error %.2f° | total %.2f ms (this runtime)%n",frames.size(),COUNT,maxError,maxYaw,(System.nanoTime()-totalStart)/1e6));
        return new Result(frames,maxError,maxYaw,report.toString());
    }
}
