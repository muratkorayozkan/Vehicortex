package com.vehicortex.inspector;

/** Second-scale rigid refinement and spatial verification; scores are not probabilities. */
final class MotionQuality {
    static final class Result {
        final RigidMotion.Pose pose;
        final double error,gap,inliers;
        final int regions;
        final String method;final double gain,offset;
        Result(RigidMotion.Pose p,double e,double g,double i,int r){this(p,e,g,i,r,"STANDARD",1,0);}
        private Result(RigidMotion.Pose p,double e,double g,double i,int r,String method,double gain,double offset){
            pose=p;error=e;gap=g;inliers=i;regions=r;this.method=method;this.gain=gain;this.offset=offset;
        }
        Result corrected(String method,double gain,double offset){return new Result(pose,error,gap,inliers,regions,method,gain,offset);}
    }
    private static final class Score {
        double error,inliers;int regions;
    }
    /** Low-scale seed and inverse consistency, high-scale refinement and disjoint validation samples.
     * Output translation is in low-scale pixels. */
    static Result estimate(int[] a,int[] b,int w,int h,int radius,int[] fineA,int[] fineB){
        Result raw=estimateRaw(a,b,w,h,radius,fineA,fineB);
        if(raw!=null)return raw;
        if(a==null||b==null||fineA==null||fineB==null||w<20||h<20||w>128||h>128||
                a.length!=w*h||b.length!=w*h||fineA.length!=4*w*h||fineB.length!=4*w*h)return null;
        // Bounded constant-exposure recovery only. Low/fine scales must agree;
        // the same forward/reverse and independent regional gates still apply.
        double offset=meanCenter(b,w,h)-meanCenter(a,w,h);
        double fineOffset=meanCenter(fineB,w*2,h*2)-meanCenter(fineA,w*2,h*2);
        if(Math.abs(offset)<12||Math.abs(offset)>45||Math.abs(offset-fineOffset)>3)return null;
        int correction=(int)Math.round(offset);
        MotionQuality.Result corrected=estimateRaw(a,shift(b,correction),w,h,radius,fineA,shift(fineB,correction));
        return corrected==null?null:corrected.corrected("OFFSET",1,-correction);
    }
    private static double meanCenter(int[] data,int w,int h){
        long sum=0;int n=0;for(int y=h/4;y<h-h/4;y++)for(int x=w/4;x<w-w/4;x++){sum+=data[y*w+x];n++;}
        return (double)sum/n;
    }
    private static int[] shift(int[] input,int offset){
        int[] out=input.clone();for(int i=0;i<out.length;i++)out[i]=Math.max(0,Math.min(255,out[i]-offset));return out;
    }
    static Result estimateRaw(int[] a,int[] b,int w,int h,int radius,int[] fineA,int[] fineB){
        if(w<20||h<20||w>128||h>128||fineA==null||fineB==null||fineA.length!=4*w*h||fineB.length!=4*w*h)return null;
        RigidMotion.Match seed=RigidMotion.estimate(a,b,w,h,radius);
        if(seed==null)return null;
        RigidMotion.Match reverse=RigidMotion.estimate(b,a,w,h,radius);
        if(reverse==null)return null;
        RigidMotion.Pose round=seed.pose.compose(reverse.pose);
        if(Math.hypot(round.x,round.y)>2.5||Math.abs(round.yaw)>2)return null;
        int fw=w*2,fh=h*2;
        int margin=radius*2+(int)Math.ceil(Math.hypot(fw/2.0,fh/2.0)*Math.sin(Math.toRadians(13)))+4;
        if(fw-2*margin<24||fh-2*margin<24)return null;
        int baseX=(int)Math.round(seed.pose.x*2),baseY=(int)Math.round(seed.pose.y*2),baseYaw=(int)Math.round(seed.pose.yaw);
        double best=Double.POSITIVE_INFINITY,bx=baseX,by=baseY,ba=baseYaw;
        for(int yaw=baseYaw-1;yaw<=baseYaw+1;yaw++)
            for(int dy=baseY-2;dy<=baseY+2;dy++)for(int dx=baseX-2;dx<=baseX+2;dx++){
                if(Math.abs(dx)>=radius*2||Math.abs(dy)>=radius*2||Math.abs(yaw)>=12)continue;
                Score score=score(fineA,fineB,fw,fh,margin,dx,dy,yaw,false);
                if(score.error<best){best=score.error;bx=dx;by=dy;ba=yaw;}
            }
        if(!GroundPlane.finite(best))return null;
        // Refine within one fine-grid half-pixel/half-degree of the best integer
        // candidate. At the full warp scale this is a 1-pixel translation step.
        double ix=bx,iy=by,ia=ba;
        for(int ay=-1;ay<=1;ay++)for(int yy=-1;yy<=1;yy++)for(int xx=-1;xx<=1;xx++){
            double dx=ix+xx*0.5,dy=iy+yy*0.5,yaw=ia+ay*0.5;
            if(Math.abs(dx)>=radius*2||Math.abs(dy)>=radius*2||Math.abs(yaw)>=12)continue;
            Score candidate=score(fineA,fineB,fw,fh,margin,dx,dy,yaw,false);
            if(candidate.error<best){best=candidate.error;bx=dx;by=dy;ba=yaw;}
        }
        Score verified=score(fineA,fineB,fw,fh,margin,bx,by,ba,true);
        if(verified.error>23||verified.inliers<0.70||verified.regions<6)return null;
        // All four quadrants need evidence; passing regions are checked inside score.
        return new Result(new RigidMotion.Pose(bx/2.0,by/2.0,ba),verified.error,seed.gap,verified.inliers,verified.regions);
    }
    private static Score score(int[] a,int[] b,int w,int h,int margin,double dx,double dy,double yaw,boolean validate){
        double cx=(w-1)/2.0,cy=(h-1)/2.0,c=Math.cos(Math.toRadians(yaw)),s=Math.sin(Math.toRadians(yaw));
        double error=0;int n=0,inliers=0,regions=0;boolean[] quadrants=new boolean[4];
        int spanX=w-2*margin,spanY=h-2*margin;
        for(int ry=0;ry<3;ry++)for(int rx=0;rx<3;rx++){
            int x0=margin+rx*spanX/3,x1=margin+(rx+1)*spanX/3,y0=margin+ry*spanY/3,y1=margin+(ry+1)*spanY/3;
            int count=0,good=0;double local=0;
            // Selection and verification use offset, nonoverlapping sample grids.
            for(int y=y0+(validate?1:0);y<y1;y+=3)for(int x=x0+(validate?1:0);x<x1;x+=3){
                double px=c*(x-cx)-s*(y-cy)+cx+dx,py=s*(x-cx)+c*(y-cy)+cy+dy;
                int e=Math.abs(RigidMotion.sample(a,w,h,px,py)-b[y*w+x]);
                local+=Math.min(e,60);count++;if(e<=24)good++;
            }
            if(count==0)continue;
            n+=count;inliers+=good;error+=local;
            if(local/count<=23&&good>=0.65*count){
                regions++;
                if(rx!=1&&ry!=1)quadrants[(ry==2?2:0)+(rx==2?1:0)]=true;
            }
        }
        Score out=new Score();out.error=n==0?Double.POSITIVE_INFINITY:error/n;out.inliers=n==0?0:(double)inliers/n;out.regions=regions;
        if(validate)for(boolean q:quadrants)if(!q)out.regions=0;
        return out;
    }
}
