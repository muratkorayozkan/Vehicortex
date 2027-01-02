package com.vehicortex.launcher;

import java.util.Locale;

/** Main-thread-only, memory-only single-entry cache and bounded request policy. */
final class NavigationPlaceCache {
    static final long TTL_MS=600_000L;
    static final class Request {
        final LauncherPolicy.NavigationPosition fix;
        final Locale locale;
        final double latitude,longitude;
        final long epoch;
        Request(LauncherPolicy.NavigationPosition fix,Locale locale,long epoch){
            this.fix=fix;this.locale=locale;this.epoch=epoch;
            double grid=fix.satellite?0.005:0.02;
            latitude=Math.max(-90,Math.min(90,Math.round(fix.latitude/grid)*grid));
            longitude=Math.max(-180,Math.min(180,Math.round(fix.longitude/grid)*grid));
        }
    }
    private LauncherPolicy.NavigationPosition current;
    private Locale locale;
    private Request pending,cached;
    private String name;
    private long resolvedAt,epoch,lastAttempt=-1;

    Request observe(LauncherPolicy.NavigationPosition fix,Locale language,long now){
        if(fix==null||!fix.fresh(now)){clear();return null;}
        current=fix;locale=language;
        if(cached!=null&&(!matches(cached,now)||now-resolvedAt>=TTL_MS)){cached=null;name=null;}
        if(name!=null||pending!=null)return null;
        if(lastAttempt>=0&&now-lastAttempt<(fix.satellite?60_000:120_000))return null;
        lastAttempt=now;
        pending=new Request(fix,language,epoch);
        return pending;
    }

    void complete(Request request,String result,long now){
        if(pending!=request)return;
        pending=null;
        if(!matches(request,now))return;
        if(result!=null&&!result.trim().isEmpty()){
            cached=request;name=result.trim();resolvedAt=now;
        }
    }

    String label(long now){
        return cached!=null&&matches(cached,now)&&now-resolvedAt<TTL_MS?name:null;
    }
    boolean resolving(long now){return pending!=null&&matches(pending,now);}

    void clear(){
        if(current!=null||cached!=null){epoch++;current=null;locale=null;cached=null;name=null;}
        // Do not release an in-flight slot or reset global cooldown. Old callbacks
        // cannot restore location after a permission, lifecycle or source change.
    }

    private boolean matches(Request request,long now){
        return current!=null&&current.fresh(now)&&request.epoch==epoch&&request.locale.equals(locale)
            &&request.fix.satellite==current.satellite
            &&distance(request.fix,current)<=(current.satellite?500:2000);
    }

    private static double distance(LauncherPolicy.NavigationPosition a,LauncherPolicy.NavigationPosition b){
        double lat=Math.toRadians(b.latitude-a.latitude),lon=Math.toRadians(b.longitude-a.longitude);
        double x=Math.sin(lat/2),y=Math.sin(lon/2);
        double h=x*x+Math.cos(Math.toRadians(a.latitude))*Math.cos(Math.toRadians(b.latitude))*y*y;
        return 12_742_000*Math.asin(Math.sqrt(Math.max(0,Math.min(1,h))));
    }

    /** Only district/locality and administrative area; never street, feature name or address line. */
    static String placeName(String district,String locality,String region){
        String primary=clean(district);
        if(primary==null)primary=clean(locality);
        String admin=clean(region);
        if(primary==null)return admin;
        return admin==null||primary.equalsIgnoreCase(admin)?primary:primary+" · "+admin;
    }

    private static String clean(String value){
        if(value==null)return null;
        String result=value.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        if(result.isEmpty()||result.length()>80)return null;
        return result;
    }
}
