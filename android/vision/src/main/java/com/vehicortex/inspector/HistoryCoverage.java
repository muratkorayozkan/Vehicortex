package com.vehicortex.inspector;

import java.util.ArrayList;
import java.util.List;
import java.util.Collections;

/** Fitted map footprint estimates, not physical visibility or measured area. */
final class HistoryCoverage {
    static final int GRID=128;
    static final class Footprint {
        final int width,height;
        final RigidMotion.Pose pose;
        final double c,s;
        final long captureMs;
        Footprint(int width,int height,RigidMotion.Pose pose){this(width,height,pose,-1);}
        Footprint(int width,int height,RigidMotion.Pose pose,long captureMs){
            if(captureMs< -1||width<1||height<1||width>GroundPlane.MAX_SIDE||height>GroundPlane.MAX_SIDE||pose==null||
                    !GroundPlane.finite(pose.x)||!GroundPlane.finite(pose.y)||!GroundPlane.finite(pose.yaw)||
                    Math.abs(pose.x)>2000||Math.abs(pose.y)>2000||Math.abs(pose.yaw)>360)
                throw new IllegalArgumentException("Invalid history footprint");
            this.width=width;this.height=height;this.pose=pose;this.captureMs=captureMs;
            c=Math.cos(Math.toRadians(pose.yaw));s=Math.sin(Math.toRadians(pose.yaw));
        }
        boolean contains(double x,double y){
            double dx=x-pose.x,dy=y-pose.y;
            return Math.abs(c*dx+s*dy)<width/2.0&&Math.abs(-s*dx+c*dy)<height/2.0;
        }
    }
    static final class Result {
        final double centerX,centerY,side;
        final int latest,older,unknown;
        final int newestIndex;
        final int[] ageCells=new int[3];
        private final List<Integer> order;
        final long referenceMs,maxAgeMs;
        private final List<Footprint> tiles;
        Result(List<Footprint> tiles,double x,double y,double side,long referenceMs,long maxAgeMs){
            this.tiles=tiles;centerX=x;centerY=y;this.side=side;this.referenceMs=referenceMs;this.maxAgeMs=maxAgeMs;
            ArrayList<Integer> eligible=new ArrayList<>();
            for(int i=0;i<tiles.size();i++)if(includes(i))eligible.add(i);
            if(referenceMs>=0)Collections.sort(eligible,(a,b)->{
                int c=Long.compare(tiles.get(a).captureMs,tiles.get(b).captureMs);
                return c!=0?c:Integer.compare(a,b);
            });
            order=Collections.unmodifiableList(eligible);
            newestIndex=order.isEmpty()?-1:order.get(order.size()-1);
            int a=0,b=0,u=0;
            for(int iy=0;iy<GRID;iy++)for(int ix=0;ix<GRID;ix++){
                int owner=ownerAt(x+((ix+.5)/GRID-.5)*side,y+((iy+.5)/GRID-.5)*side);
                if(owner==0)u++;
                else{
                    if(owner-1==newestIndex)a++;else b++;
                    int band=ageBand(owner-1);if(band>=0)ageCells[band]++;
                }
            }
            latest=a;older=b;unknown=u;
        }
        /** Oldest to newest eligible observation; same timestamp uses input order. */
        List<Integer> drawOrder(){return order;}
        boolean includes(int i){
            if(referenceMs<0)return true;
            long time=tiles.get(i).captureMs;
            return time>=0&&time<=referenceMs&&referenceMs-time<=maxAgeMs;
        }
        /** 0: <= quarter-window, 1: <= half-window, 2: older within window; -1: unknown/excluded. */
        int ageBand(int i){
            if(referenceMs<0||!includes(i))return -1;
            long age=referenceMs-tiles.get(i).captureMs;
            return age<=maxAgeMs/4?0:age<=maxAgeMs/2?1:2;
        }
        /** One-based tile index, zero for unknown. Actual capture time wins for timed coverage. */
        int ownerAt(double x,double y){
            for(int j=order.size()-1;j>=0;j--){
                int i=order.get(j);if(tiles.get(i).contains(x,y))return i+1;
            }
            return 0;
        }
        double percent(int cells){return 100.0*cells/(GRID*GRID);}
    }
    static Result measure(List<Footprint> tiles){return measure(tiles,-1,-1);}
    /** Explicit time domain: exclude unknown, future and expired captures. Never infer from file order. */
    static Result measureAt(List<Footprint> tiles,long referenceMs,long maxAgeMs){
        if(referenceMs<0||maxAgeMs<0)throw new IllegalArgumentException("Invalid coverage clock");
        return measure(tiles,referenceMs,maxAgeMs);
    }
    private static Result measure(List<Footprint> tiles,long referenceMs,long maxAgeMs){
        if(tiles==null||tiles.isEmpty()||tiles.size()>12)throw new IllegalArgumentException("Expected 1–12 tiles");
        List<Footprint> copy=new ArrayList<>(tiles);
        double left=Double.POSITIVE_INFINITY,top=left,right=Double.NEGATIVE_INFINITY,bottom=right;
        for(Footprint tile:copy){
            double hw=(Math.abs(tile.c)*tile.width+Math.abs(tile.s)*tile.height)/2;
            double hh=(Math.abs(tile.s)*tile.width+Math.abs(tile.c)*tile.height)/2;
            left=Math.min(left,tile.pose.x-hw);right=Math.max(right,tile.pose.x+hw);
            top=Math.min(top,tile.pose.y-hh);bottom=Math.max(bottom,tile.pose.y+hh);
        }
        return new Result(copy,(left+right)/2,(top+bottom)/2,Math.max(right-left,bottom-top)+48,referenceMs,maxAgeMs);
    }
}
