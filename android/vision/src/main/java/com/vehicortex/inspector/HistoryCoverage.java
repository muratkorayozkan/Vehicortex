package com.vehicortex.inspector;

import java.util.ArrayList;
import java.util.List;

/** Fitted map footprint estimates, not physical visibility or measured area. */
final class HistoryCoverage {
    static final int GRID=128;
    static final class Footprint {
        final int width,height;
        final RigidMotion.Pose pose;
        final double c,s;
        Footprint(int width,int height,RigidMotion.Pose pose){
            if(width<1||height<1||width>GroundPlane.MAX_SIDE||height>GroundPlane.MAX_SIDE||pose==null||
                    !GroundPlane.finite(pose.x)||!GroundPlane.finite(pose.y)||!GroundPlane.finite(pose.yaw)||
                    Math.abs(pose.x)>2000||Math.abs(pose.y)>2000||Math.abs(pose.yaw)>360)
                throw new IllegalArgumentException("Invalid history footprint");
            this.width=width;this.height=height;this.pose=pose;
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
        private final List<Footprint> tiles;
        Result(List<Footprint> tiles,double x,double y,double side){
            this.tiles=tiles;centerX=x;centerY=y;this.side=side;
            int a=0,b=0,u=0;
            for(int iy=0;iy<GRID;iy++)for(int ix=0;ix<GRID;ix++){
                int owner=ownerAt(x+((ix+.5)/GRID-.5)*side,y+((iy+.5)/GRID-.5)*side);
                if(owner==0)u++;else if(owner==tiles.size())a++;else b++;
            }
            latest=a;older=b;unknown=u;
        }
        /** One-based tile index, zero for unknown; newest observation wins. */
        int ownerAt(double x,double y){
            for(int i=tiles.size()-1;i>=0;i--)if(tiles.get(i).contains(x,y))return i+1;
            return 0;
        }
        double percent(int cells){return 100.0*cells/(GRID*GRID);}
    }
    static Result measure(List<Footprint> tiles){
        if(tiles==null||tiles.isEmpty()||tiles.size()>12)throw new IllegalArgumentException("Expected 1–12 tiles");
        List<Footprint> copy=new ArrayList<>(tiles);
        double left=Double.POSITIVE_INFINITY,top=left,right=Double.NEGATIVE_INFINITY,bottom=right;
        for(Footprint tile:copy){
            double hw=(Math.abs(tile.c)*tile.width+Math.abs(tile.s)*tile.height)/2;
            double hh=(Math.abs(tile.s)*tile.width+Math.abs(tile.c)*tile.height)/2;
            left=Math.min(left,tile.pose.x-hw);right=Math.max(right,tile.pose.x+hw);
            top=Math.min(top,tile.pose.y-hh);bottom=Math.max(bottom,tile.pose.y+hh);
        }
        return new Result(copy,(left+right)/2,(top+bottom)/2,Math.max(right-left,bottom-top)+48);
    }
}
