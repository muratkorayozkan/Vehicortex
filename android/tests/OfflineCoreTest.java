package com.vehicortex.inspector;

import java.io.StringReader;
import java.util.Random;

public final class OfflineCoreTest {
    private static int checks;
    static void expect(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    public static void main(String[] args)throws Exception{
        CanLog.Frame f=CanLog.parse("(1.25) can0 123#00A1FF");
        expect(f!=null&&f.time.equals("1.25")&&f.hex().equals("00A1FF"),"compact candump");
        expect(CanLog.parse("can0 18DAF110 [2] 01 ff").hex().equals("01FF"),"extended frame");
        expect(CanLog.parse("can0 000#")!=null,"zero length");
        for(String bad:new String[]{"can0 800#00","can0 20000000#01","can0 123#1","can0 123#R","can0 123##101","can0 123 [2] 01","can0 123#001122334455667788","garbage"})
            expect(CanLog.parse(bad)==null,"reject "+bad);
        CanLog.Result r=CanLog.read(new StringReader("can0 123#0011\ncan0 123#0122\ncan0 123#01\ncan0 7E8#04410C0FA0000000\ncan0 7E8#03410D2400000000\nbad\ncan1 123#00"));
        expect(r.accepted==6&&r.rejected==1&&r.ids.size()==3,"accounting");
        CanLog.Stats s=r.ids.get("can0 123");
        expect(s.count==3&&s.payloadChanges==2&&s.lengthChanges==1&&s.byteChanges[0]==1&&s.byteChanges[1]==1,"change counts");
        expect(r.obd.get("can0 7E8 RPM").equals("1000.00 rpm"),"rpm candidate");
        expect(r.obd.get("can0 7E8 speed").equals("36 km/h"),"speed candidate");
        expect(!r.render("can1").contains("can0 123 |"),"ID filter");
        expect(CanLog.read(new StringReader("can0 7E8#04410C00")).obd.isEmpty(),"truncated OBD");
        StringBuilder big=new StringBuilder();for(int i=0;i<600;i++)big.append('X');
        big.append("\ncan0 010#01");
        expect(CanLog.read(new StringReader(big.toString())).accepted==1,"oversized line skipped");
        expect(VisionMath.clockwiseConvex(new float[]{0,0,100,0,100,100,0,100}),"valid quad");
        expect(!VisionMath.clockwiseConvex(new float[]{0,0,100,100,100,0,0,100}),"crossed quad");
        expect(!VisionMath.clockwiseConvex(new float[]{0,0,0,0,100,100,0,100}),"duplicate point");
        expect(!VisionMath.clockwiseConvex(new float[]{0,0,0,100,100,100,100,0}),"wrong order");
        int w=64,h=64;int[] prev=new int[w*h],cur=new int[w*h];Random random=new Random(17);
        for(int i=0;i<prev.length;i++)prev[i]=random.nextInt(256);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)if(x+3<w&&y>=2)cur[y*w+x]=prev[(y-2)*w+x+3];
        VisionMath.Shift shift=VisionMath.estimate(prev,cur,w,h,8);
        expect(shift!=null&&shift.dx==3&&shift.dy==-2,"known translation");
        expect(VisionMath.estimate(new int[w*h],new int[w*h],w,h,8)==null,"reject flat image");
        expect(VisionMath.estimate(prev,new int[w*h],w,h,8)==null,"reject no texture");
        CanLog.Result timed=CanLog.read(new StringReader("(1.000) can0 123#00\n(1.010) can0 123#01\n(1.030) can0 123#02\n(1.020) can0 123#03"));
        CanLog.Stats ts=timed.ids.get("can0 123");
        expect(ts.intervals==2&&ts.nonMonotonic==1&&Math.abs(ts.intervalSum-0.03)<0.000001,"timestamp interval accounting");
        expect(ts.intervalSummary().equals("15.00 / 10.00 / 20.00"),"timing summary");
        expect(timed.csv("123").contains("15.000,10.000,20.000,1"),"CSV timing columns");
        expect(CanLog.read(new StringReader("=bus 123#01")).csv("").contains("\"'=bus 123\""),"CSV formula label escaped");
        StringBuilder large=new StringBuilder();
        for(int i=0;i<CanLog.MAX_LINES+1;i++)large.append("can0 123#01020304\n");
        long started=System.nanoTime();CanLog.Result bounded=CanLog.read(new StringReader(large.toString()));
        expect(bounded.limited&&bounded.accepted==CanLog.MAX_LINES&&bounded.recent.size()==200,"bounded large import");
        System.out.println("Large log: "+bounded.accepted+" frames in "+(System.nanoTime()-started)/1_000_000+" ms (host, not head unit)");
        GroundPlane.Size measured=GroundPlane.output(3,5);
        expect(measured.measured&&measured.width==240&&measured.height==400,"metric dimensions");
        expect(!GroundPlane.output(0,0).measured,"unmeasured dimensions");
        try{GroundPlane.output(0,3);expect(false,"reject partial metric");}catch(IllegalArgumentException e){expect(true,"reject partial metric");}
        float[] source={20,10,80,10,100,90,0,90},destination={0,0,240,0,240,400,0,400};
        double[] transform=GroundPlane.homography(source,destination);
        expect(transform!=null,"perspective solution");
        for(int i=0;i<4;i++){
            double[] point=GroundPlane.project(transform,source[2*i],source[2*i+1]);
            expect(point!=null&&Math.abs(point[0]-destination[2*i])<0.001&&Math.abs(point[1]-destination[2*i+1])<0.001,"perspective corner "+i);
        }
        expect(GroundPlane.homography(new float[]{0,0,1,0,2,0,3,0},destination)==null,"degenerate plane");
        int[] texture=RigidMotion.texture(96,96);
        RigidMotion.Pose known=new RigidMotion.Pose(6,-4,6);
        RigidMotion.Match match=RigidMotion.estimate(texture,RigidMotion.syntheticView(texture,96,96,known),96,96,12);
        expect(match!=null&&Math.abs(match.pose.x-6)<=1&&Math.abs(match.pose.y+4)<=1&&Math.abs(match.pose.yaw-6)<=1,"known rigid translation and yaw");
        expect(RigidMotion.estimate(new int[96*96],new int[96*96],96,96,12)==null,"reject textureless rigid match");
        RigidMotion.Pose composed=new RigidMotion.Pose(10,20,90).compose(new RigidMotion.Pose(5,0,10));
        expect(Math.abs(composed.x-10)<1e-6&&Math.abs(composed.y-25)<1e-6&&composed.yaw==100,"pose composition");
        ParkingGeometry.Point straight=ParkingGeometry.path(2.65,0,-4,0,0);
        expect(straight.x==0&&straight.y==-4,"straight reverse trajectory");
        ParkingGeometry.Point left=ParkingGeometry.path(2.65,-20,-4,0,0),right=ParkingGeometry.path(2.65,20,-4,0,0);
        expect(Math.abs(left.x+right.x)<1e-8&&Math.abs(left.y-right.y)<1e-8,"symmetric simulated steering");
        ParkingGeometry.Point offset=ParkingGeometry.path(2.65,0,0,0.9,0.8);
        expect(offset.x==0.9&&offset.y==-0.8,"rear body corner");
        expect(CameraDiagnostics.rate(true,40,10,2000,1000)==30,"camera FPS sampling");
        expect(CameraDiagnostics.rate(false,40,10,2000,1000)==0,"closed camera FPS zero");
        expect(CameraDiagnostics.rate(true,0,10,2000,1000)==0,"new session cannot produce negative FPS");
        expect(CameraDiagnostics.rate(true,8,0,1000,0)==0,"first camera sample");
        expect(CameraDiagnostics.summary(false,2000,1900,1900,1920,1080,17,3110400,29.9,468,468)
                .contains("FPS 0.0 | frames 468 changes 468 | CLOSED"),"closed report ignores cached live rate");
        expect(CameraDiagnostics.summary(true,3000,1000,1000,1920,1080,17,3110400,0,20,20)
                .endsWith("NO RECENT CALLBACK"),"no recent frame");
        expect(CameraDiagnostics.summary(true,4000,3900,1000,1920,1080,17,3110400,30,20,1)
                .endsWith("UNCHANGED SAMPLES - signal unverified"),"frozen callback diagnostic");
        expect(CameraDiagnostics.recentChanging(true,4000,3900,3800),"recent changing callback");
        expect(!CameraDiagnostics.recentChanging(false,4000,3900,3800),"closed camera cover");
        System.out.println("PASS: "+checks+" offline core checks");
    }
}
