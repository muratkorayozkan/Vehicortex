package com.vehicortex.inspector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Bounded feature-based fallback for planar offline registration. No physical pose claim. */
final class AdaptiveMotion {
    private static final int MAX_FEATURES=120, PATCH=7, BORDER=12, MIN_MATCHES=8;
    private static final int[] ANGLES={-20,-10,0,10,20};
    static final class Outcome {
        final MotionQuality.Result motion;
        final String detail;
        Outcome(MotionQuality.Result motion,String detail){this.motion=motion;this.detail=detail;}
    }
    private static final class Feature {
        final int x,y;
        final double strength;
        final float[][] descriptors;
        Feature(int x,int y,double strength,float[][] descriptors){this.x=x;this.y=y;this.strength=strength;this.descriptors=descriptors;}
    }
    private static final class Pair {
        final Feature a,b;
        Pair(Feature a,Feature b){this.a=a;this.b=b;}
    }
    private static final class Model {
        final double x,y,angle;
        Model(double x,double y,double angle){this.x=x;this.y=y;this.angle=angle;}
    }
    private static final class Evidence {
        int total,good,regions,eligible;
        double error,overlap,gain,offset;boolean photometricFit;
    }
    private static Outcome reject(String stage,String details){return new Outcome(null,"FEATURE_RANSAC rejected: "+stage+" | "+details);}
    static Outcome estimate(int[] a,int[] b,int w,int h,int radius,int[] fineA,int[] fineB,boolean exposure){
        if(w<20||h<20||w>128||h>128||radius<2||radius>12||!valid(a,w*h)||!valid(b,w*h)||!valid(fineA,4*w*h)||!valid(fineB,4*w*h))
            return reject("invalid input","image dimensions, radius or samples");
        MotionQuality.Result standard=exposure?ExposureMotion.estimate(a,b,w,h,radius,fineA,fineB):MotionQuality.estimate(a,b,w,h,radius,fineA,fineB);
        Outcome feature=features(fineA,fineB,w*2,h*2,exposure);
        if(standard==null)return feature;
        Model direct=new Model(standard.pose.x*2,standard.pose.y*2,Math.toRadians(standard.pose.yaw));
        Evidence wide=verify(fineA,fineB,w*2,h*2,direct,exposure);
        String directDetails=wide.photometricFit?String.format(Locale.US,"direct wide overlap %.1f%% | agreement %.1f%% | regions %d/%d",100*wide.overlap,wide.total==0?0:100.0*wide.good/wide.total,wide.regions,wide.eligible):"direct wide photometric fit rejected";
        if(!passes(wide))return new Outcome(feature.motion,"Direct candidate failed wide validation ("+directDetails+"); "+feature.detail);
        if(feature.motion!=null&&(Math.hypot(standard.pose.x-feature.motion.pose.x,standard.pose.y-feature.motion.pose.y)>1.5||Math.abs(standard.pose.yaw-feature.motion.pose.yaw)>2))
            return reject("direct and feature estimates disagree",directDetails+" | "+feature.detail);
        return new Outcome(standard,"Direct registration and wide validation accepted | "+directDetails+" | "+(feature.motion==null?feature.detail:"feature consensus agrees"));
    }
    private static boolean valid(int[] data,int n){
        if(data==null||data.length!=n)return false;for(int v:data)if(v<0||v>255)return false;return true;
    }
    // Shi–Tomasi corner selection with non-maximum spacing, bounded feature count and
    // normalized rotation-bank patch descriptors. This is not OpenCV ORB.
    private static List<Feature> detect(int[] data,int w,int h,boolean rotate){
        List<Feature> candidates=new ArrayList<>();
        for(int y=BORDER;y<h-BORDER;y++)for(int x=BORDER;x<w-BORDER;x++){
            double xx=0,yy=0,xy=0;
            for(int v=-2;v<=2;v++)for(int u=-2;u<=2;u++){
                int i=(y+v)*w+x+u,dx=data[i+1]-data[i-1],dy=data[i+w]-data[i-w];
                xx+=dx*dx;yy+=dy*dy;xy+=dx*dy;
            }
            double eig=(xx+yy-Math.hypot(xx-yy,2*xy))/2;
            if(eig>1200)candidates.add(new Feature(x,y,eig,null));
        }
        Collections.sort(candidates,(f,g)->Double.compare(g.strength,f.strength));
        List<Feature> result=new ArrayList<>();
        for(Feature f:candidates){
            boolean near=false;for(Feature other:result)if(Math.hypot(f.x-other.x,f.y-other.y)<8){near=true;break;}
            if(near)continue;
            int n=rotate?ANGLES.length:1;float[][] descriptors=new float[n][];
            for(int k=0;k<n;k++)descriptors[k]=descriptor(data,w,h,f.x,f.y,rotate?ANGLES[k]:0);
            if(descriptors[rotate?2:0]!=null)result.add(new Feature(f.x,f.y,f.strength,descriptors));
            if(result.size()==MAX_FEATURES)break;
        }
        return result;
    }
    private static float[] descriptor(int[] data,int w,int h,int x,int y,int angle){
        float[] d=new float[PATCH*PATCH];double c=Math.cos(Math.toRadians(angle)),s=Math.sin(Math.toRadians(angle)),sum=0,sq=0;int k=0;
        for(int v=-3;v<=3;v++)for(int u=-3;u<=3;u++){
            float p=RigidMotion.sample(data,w,h,x+2*(c*u-s*v),y+2*(s*u+c*v));d[k++]=p;sum+=p;sq+=p*p;
        }
        double mean=sum/d.length,norm=Math.sqrt(Math.max(0,sq-sum*mean));
        if(norm<9*Math.sqrt(d.length))return null;
        for(int i=0;i<d.length;i++)d[i]=(float)((d[i]-mean)/norm);
        return d;
    }
    private static double distance(Feature a,Feature b){
        double best=Double.POSITIVE_INFINITY;
        for(float[] d:b.descriptors){if(d==null)continue;double cost=0;for(int k=0;k<d.length;k++){double e=a.descriptors[0][k]-d[k];cost+=e*e;}best=Math.min(best,cost);}
        return best;
    }
    private static List<Pair> match(List<Feature> a,List<Feature> b){
        int[] ab=new int[a.size()],ba=new int[b.size()];double[] bestA=new double[a.size()],secondA=new double[a.size()],bestB=new double[b.size()],secondB=new double[b.size()];
        java.util.Arrays.fill(ab,-1);java.util.Arrays.fill(ba,-1);java.util.Arrays.fill(bestA,Double.POSITIVE_INFINITY);java.util.Arrays.fill(bestB,Double.POSITIVE_INFINITY);java.util.Arrays.fill(secondA,Double.POSITIVE_INFINITY);java.util.Arrays.fill(secondB,Double.POSITIVE_INFINITY);
        for(int i=0;i<a.size();i++)for(int j=0;j<b.size();j++){
            double d=distance(a.get(i),b.get(j));
            if(d<bestA[i]){secondA[i]=bestA[i];bestA[i]=d;ab[i]=j;}else if(d<secondA[i])secondA[i]=d;
            if(d<bestB[j]){secondB[j]=bestB[j];bestB[j]=d;ba[j]=i;}else if(d<secondB[j])secondB[j]=d;
        }
        List<Pair> out=new ArrayList<>();
        for(int i=0;i<a.size();i++){int j=ab[i];if(j>=0&&ba[j]==i&&bestA[i]<.38&&bestA[i]<.70*secondA[i]&&bestB[j]<.70*secondB[j])out.add(new Pair(a.get(i),b.get(j)));}
        return out;
    }
    private static Model fromPair(Pair p,Pair q,int w,int h){
        double ax=q.a.x-p.a.x,ay=q.a.y-p.a.y,bx=q.b.x-p.b.x,by=q.b.y-p.b.y;
        double da=Math.hypot(ax,ay),db=Math.hypot(bx,by);
        if(db<18||da<18||da/db<.90||da/db>1.10)return null;
        double angle=Math.atan2(ay,ax)-Math.atan2(by,bx);angle=Math.atan2(Math.sin(angle),Math.cos(angle));
        double cx=(w-1)/2.0,cy=(h-1)/2.0,c=Math.cos(angle),s=Math.sin(angle);
        Model m=new Model(p.a.x-cx-c*(p.b.x-cx)+s*(p.b.y-cy),p.a.y-cy-s*(p.b.x-cx)-c*(p.b.y-cy),angle);
        return bounded(m,w,h)?m:null;
    }
    private static boolean bounded(Model m,int w,int h){return Math.abs(m.angle)<=Math.toRadians(20)&&Math.hypot(m.x,m.y)<=.34*Math.min(w,h);}
    private static double residual(Pair p,Model m,int w,int h){
        double cx=(w-1)/2.0,cy=(h-1)/2.0,c=Math.cos(m.angle),s=Math.sin(m.angle),x=p.b.x-cx,y=p.b.y-cy;
        return Math.hypot(p.a.x-(cx+c*x-s*y+m.x),p.a.y-(cy+s*x+c*y+m.y));
    }
    private static List<Pair> inliers(List<Pair> pairs,Model m,int w,int h){
        List<Pair> out=new ArrayList<>();for(Pair p:pairs)if(residual(p,m,w,h)<=3.0)out.add(p);return out;
    }
    private static Model refine(List<Pair> pairs,int w,int h){
        double ax=0,ay=0,bx=0,by=0;
        for(Pair p:pairs){ax+=p.a.x;ay+=p.a.y;bx+=p.b.x;by+=p.b.y;}
        int n=pairs.size();ax/=n;ay/=n;bx/=n;by/=n;
        double dot=0,cross=0,variance=0;
        for(Pair p:pairs){double x=p.b.x-bx,y=p.b.y-by,u=p.a.x-ax,v=p.a.y-ay;dot+=x*u+y*v;cross+=x*v-y*u;variance+=x*x+y*y;}
        double scale=Math.hypot(dot,cross)/variance;
        if(!(scale>=.95&&scale<=1.05))return null;
        double angle=Math.atan2(cross,dot),c=Math.cos(angle),s=Math.sin(angle),cx=(w-1)/2.0,cy=(h-1)/2.0;
        Model m=new Model(ax-cx-c*(bx-cx)+s*(by-cy),ay-cy-s*(bx-cx)-c*(by-cy),angle);
        return bounded(m,w,h)?m:null;
    }
    private static int spread(List<Pair> in,int w,int h){
        boolean[] cells=new boolean[9];int minX=w,minY=h,maxX=0,maxY=0;
        for(Pair p:in){cells[Math.min(2,p.b.y*3/h)*3+Math.min(2,p.b.x*3/w)]=true;minX=Math.min(minX,p.b.x);minY=Math.min(minY,p.b.y);maxX=Math.max(maxX,p.b.x);maxY=Math.max(maxY,p.b.y);}
        int count=0;for(boolean b:cells)if(b)count++;
        return maxX-minX>=.28*w&&maxY-minY>=.28*h?count:0;
    }
    static Outcome features(int[] a,int[] b,int w,int h,boolean exposure){
        if(w<40||h<40||w>256||h>256||!valid(a,w*h)||!valid(b,w*h))return reject("invalid fine image","dimensions or samples");
        List<Feature> fa=detect(a,w,h,false),fb=detect(b,w,h,true);List<Pair> pairs=match(fa,fb);
        String counts=String.format(Locale.US,"features %d/%d | mutual matches %d",fa.size(),fb.size(),pairs.size());
        if(pairs.size()<MIN_MATCHES)return reject("insufficient unique features",counts);
        Model best=null;List<Pair> consensus=new ArrayList<>();double bestError=Double.POSITIVE_INFINITY;
        for(int i=0;i<pairs.size();i++)for(int j=i+1;j<pairs.size();j++){
            Model m=fromPair(pairs.get(i),pairs.get(j),w,h);if(m==null)continue;
            List<Pair> in=inliers(pairs,m,w,h);double err=0;for(Pair p:in)err+=residual(p,m,w,h);
            if(in.size()>consensus.size()||(in.size()==consensus.size()&&err<bestError)){best=m;consensus=in;bestError=err;}
        }
        if(best==null||consensus.size()<MIN_MATCHES||consensus.size()<.55*pairs.size())return reject("no rigid consensus",counts+" | inliers "+consensus.size());
        Model m=refine(consensus,w,h);
        if(m==null)return reject("scale/angle/translation outside rigid bounds",counts);
        consensus=inliers(pairs,m,w,h);m=refine(consensus,w,h);
        if(m==null||consensus.size()<MIN_MATCHES||consensus.size()<.55*pairs.size()||spread(consensus,w,h)<4)return reject("insufficient spatial consensus",counts+" | inliers "+consensus.size());
        Evidence ev=verify(a,b,w,h,m,exposure);
        String diagnostics=String.format(Locale.US,"%s | RANSAC inliers %d/%d | %s",counts,consensus.size(),pairs.size(),ev.photometricFit?String.format(Locale.US,"overlap %.1f%% | dense agreement %.1f%% | regions %d/%d",100*ev.overlap,ev.total==0?0:100.0*ev.good/ev.total,ev.regions,ev.eligible):"photometric fit rejected; overlap not evaluated");
        if(!passes(ev))return reject("independent overlap validation",diagnostics);
        MotionQuality.Result motion=new MotionQuality.Result(new RigidMotion.Pose(m.x/2,m.y/2,Math.toDegrees(m.angle)),ev.error,0,(double)ev.good/ev.total,ev.regions).corrected("FEATURE_RANSAC",ev.gain,ev.offset);
        return new Outcome(motion,diagnostics+" | direct gap not applicable");
    }
    private static boolean passes(Evidence e){return e.overlap>=.55&&e.total>0&&e.good>=.78*e.total&&e.regions>=5&&e.regions>=.80*e.eligible&&e.error<=23;}
    private static Evidence verify(int[] a,int[] b,int w,int h,Model m,boolean exposure){
        Evidence out=new Evidence();double cx=(w-1)/2.0,cy=(h-1)/2.0,c=Math.cos(m.angle),s=Math.sin(m.angle);
        // Dense interleaved holdout grid. Fit gain/offset on one grid, evaluate on a separate grid.
        double sa=0,sb=0,sbb=0,sab=0;int fit=0;
        for(int y=5;y<h-5;y+=4)for(int x=5;x<w-5;x+=4){
            double px=c*(x-cx)-s*(y-cy)+cx+m.x,py=s*(x-cx)+c*(y-cy)+cy+m.y;
            if(px<5||py<5||px>=w-5||py>=h-5)continue;
            int u=RigidMotion.sample(a,w,h,px,py),v=b[y*w+x];sa+=u;sb+=v;sbb+=v*v;sab+=u*v;fit++;
        }
        double variance=sbb-sb*sb/Math.max(1,fit);
        if(fit<100||variance<fit*100)return out;
        out.gain=(sab-sa*sb/fit)/variance;out.offset=(sa-out.gain*sb)/fit;
        if(out.gain<(exposure?.60:.75)||out.gain>(exposure?1.65:1.33)||Math.abs(out.offset)>(exposure?75:45))return out;
        out.photometricFit=true;
        int[] possible=new int[9],counts=new int[9],good=new int[9];double[] err=new double[9];int all=0;
        for(int y=7;y<h-5;y+=4)for(int x=7;x<w-5;x+=4){
            int region=Math.min(2,y*3/h)*3+Math.min(2,x*3/w);possible[region]++;all++;
            double px=c*(x-cx)-s*(y-cy)+cx+m.x,py=s*(x-cx)+c*(y-cy)+cy+m.y;
            if(px<5||py<5||px>=w-5||py>=h-5)continue;
            double pred=out.gain*b[y*w+x]+out.offset,e=Math.abs(RigidMotion.sample(a,w,h,px,py)-pred);
            counts[region]++;out.total++;if(e<=24){good[region]++;out.good++;}
            err[region]+=Math.min(e,60);out.error+=Math.min(e,60);
        }
        out.overlap=(double)out.total/Math.max(1,all);out.error/=Math.max(1,out.total);
        for(int k=0;k<9;k++)if(counts[k]>=Math.max(12,.3*possible[k])){out.eligible++;if(good[k]>=.72*counts[k]&&err[k]/counts[k]<=23)out.regions++;}
        return out;
    }
}
