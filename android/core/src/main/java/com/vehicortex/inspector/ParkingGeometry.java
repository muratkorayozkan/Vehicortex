package com.vehicortex.inspector;

/** Illustrative kinematic bicycle model for explicitly simulated front-wheel angles. */
final class ParkingGeometry {
    static final class Point {
        final double x,y,heading;
        Point(double x,double y,double heading){this.x=x;this.y=y;this.heading=heading;}
    }
    private static boolean finite(double x){return !Double.isNaN(x)&&!Double.isInfinite(x);}
    static Point path(double wheelbase,double wheelAngleDeg,double distance,double lateralOffset,double rearOverhang){
        if(!finite(wheelbase)||wheelbase<1||wheelbase>5||!finite(wheelAngleDeg)||Math.abs(wheelAngleDeg)>50||
                !finite(distance)||Math.abs(distance)>30||!finite(lateralOffset)||Math.abs(lateralOffset)>3||
                !finite(rearOverhang)||rearOverhang<0||rearOverhang>3)throw new IllegalArgumentException("Geometry outside demo bounds");
        double k=Math.tan(Math.toRadians(wheelAngleDeg))/wheelbase,h=k*distance;
        double x=Math.abs(k)<1e-9?0:(1-Math.cos(h))/k;
        double y=Math.abs(k)<1e-9?distance:Math.sin(h)/k;
        return new Point(x+lateralOffset*Math.cos(h)-rearOverhang*Math.sin(h),
                y-lateralOffset*Math.sin(h)-rearOverhang*Math.cos(h),h);
    }
}
