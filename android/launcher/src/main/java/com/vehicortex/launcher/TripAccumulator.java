package com.vehicortex.launcher;

import com.vehicortex.vehicle.VehicleState;

/** Foreground-only GPS journey; rejects inaccurate, stale or discontinuous segments. */
final class TripAccumulator {
    private double distance;
    private long first=-1,last=-1,sampled;
    private double lat,lon,maxSpeed;
    private int fixes;
    boolean add(double latitude,double longitude,double accuracy,double speed,long time){
        if(!VehicleState.finite(latitude)||!VehicleState.finite(longitude)||Math.abs(latitude)>90||Math.abs(longitude)>180
                ||!VehicleState.finite(accuracy)||accuracy<0||accuracy>35||!VehicleState.finite(speed)||speed<0||speed>85||time<0||time<=last)return false;
        if(first<0)first=time;
        if(last>=0){
            double seconds=(time-last)/1000.0;
            double d=distanceMetres(lat,lon,latitude,longitude);
            if(seconds<=10&&d<=85*seconds&&d>=Math.max(3,accuracy*0.5)){distance+=d;sampled+=time-last;}
        }
        last=time;lat=latitude;lon=longitude;fixes++;maxSpeed=Math.max(maxSpeed,speed*3.6);return true;
    }
    static double distanceMetres(double a,double b,double c,double d){
        double x=Math.toRadians(c-a),y=Math.toRadians(d-b);
        double h=Math.pow(Math.sin(x/2),2)+Math.cos(Math.toRadians(a))*Math.cos(Math.toRadians(c))*Math.pow(Math.sin(y/2),2);
        return 6371000.0*2*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
    }
    double km(){return distance/1000;}
    long durationMs(){return last<0?0:last-first;}
    double average(){return durationMs()==0?0:km()/(durationMs()/3600000.0);}
    double max(){return maxSpeed;}
    int fixes(){return fixes;}
}
