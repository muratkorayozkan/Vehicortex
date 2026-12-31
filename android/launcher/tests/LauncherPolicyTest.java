package com.vehicortex.launcher;

public final class LauncherPolicyTest {
    private static int count;
    private static void check(boolean valid,String message){if(!valid)throw new AssertionError(message);count++;}
    public static void main(String[] args){
        check(LauncherPolicy.appColumns(320)==2,"compact portrait");
        check(LauncherPolicy.appColumns(440)==3,"medium width");
        check(LauncherPolicy.appColumns(682)==4,"1024x600 at 240 dpi");
        check(LauncherPolicy.appColumns(900)==5,"large screen");
        check(LauncherPolicy.splitHome(682,true),"target landscape layout");
        check(!LauncherPolicy.splitHome(400,true),"narrow landscape");
        check(!LauncherPolicy.splitHome(682,false),"portrait layout");
        check(LauncherPolicy.matches("İstanbul Harita","example.maps","istanbul"),"Turkish I");
        check(LauncherPolicy.matches("Müzik","example.audio","muzik"),"diacritics");
        check(LauncherPolicy.matches("Maps","example.maps","EXAMPLE"),"package search");
        check(LauncherPolicy.matches("Maps","example.maps"," "),"empty search");
        check(!LauncherPolicy.matches("Maps","example.maps","camera"),"nonmatching search");
        VehicleState vehicle=new VehicleState();
        check(vehicle.read(VehicleState.Signal.SPEED,1000)==null,"missing telemetry unknown");
        check(vehicle.put(VehicleState.Signal.SPEED,50,VehicleState.Source.GPS,1000),"GPS speed accepted");
        check(vehicle.source(VehicleState.Signal.SPEED,1001).equals("GPS"),"GPS provenance");
        check(vehicle.read(VehicleState.Signal.SPEED,6000)!=null,"fresh boundary");
        check(vehicle.read(VehicleState.Signal.SPEED,6001)==null,"stale telemetry unknown");
        check(vehicle.read(VehicleState.Signal.SPEED,999)==null,"future telemetry unknown");
        check(!vehicle.put(VehicleState.Signal.SPEED,60,VehicleState.Source.GPS,900),"out-of-order rejected");
        check(!vehicle.put(VehicleState.Signal.RPM,900,VehicleState.Source.GPS,1000),"GPS cannot supply rpm");
        check(!vehicle.put(VehicleState.Signal.RPM,Double.NaN,VehicleState.Source.CAN,1000),"nonfinite rejected");
        check(!vehicle.put(VehicleState.Signal.FUEL,150,VehicleState.Source.CAN,1000),"range checked");
        check(!vehicle.put(VehicleState.Signal.HEADLIGHTS,0.5,VehicleState.Source.CAN,1000),"binary validated");
        check(vehicle.put(VehicleState.Signal.HEADLIGHTS,1,VehicleState.Source.CAN,1000),"headlights on");
        check(vehicle.active(VehicleState.Signal.HEADLIGHTS,1001),"headlight graphic active");
        check(!vehicle.active(VehicleState.Signal.HEADLIGHTS,7000),"stale lamp not active");
        VehicleState preview=new VehicleState();
        check(preview.put(VehicleState.Signal.DOOR_FL,1,VehicleState.Source.DEMO,1),"demo door");
        check(preview.active(VehicleState.Signal.DOOR_FL,9000),"demo stays until clear");
        check(vehicle.read(VehicleState.Signal.DOOR_FL,9000)==null,"demo independent");
        preview.clear();check(!preview.active(VehicleState.Signal.DOOR_FL,9000),"demo clear");
        TripAccumulator trip=new TripAccumulator();
        check(!trip.add(0,0,50,10,1000),"bad accuracy rejected");
        check(trip.add(0,0,5,10,1000),"first fix");
        check(trip.add(0,0.0001,5,10,2000),"second fix");
        check(trip.km()>0.010&&trip.km()<0.012,"distance correct");
        check(!trip.add(0,0.0001,5,10,2000),"duplicate time rejected");
        double before=trip.km();
        check(trip.add(0,10,5,10,3000),"jump establishes new baseline");
        check(trip.km()==before,"jump excluded");
        check(trip.add(0,10.0001,5,10,20000),"gap establishes new baseline");
        check(trip.km()==before,"gap excluded");
        check(trip.max()==36.0,"speed units");
        check(trip.durationMs()==19000,"trip duration");
        System.out.println("PASS: "+count+" launcher policy checks");
    }
}
