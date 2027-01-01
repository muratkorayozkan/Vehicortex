package com.vehicortex.inspector;
import com.vehicortex.vehicle.VehicleState;
import com.vehicortex.vehicle.OemDiscovery;

import java.io.StringReader;
import java.util.Random;
import java.util.Arrays;
import java.util.ArrayList;

public final class OfflineCoreTest {
    private static int checks;
    static void expect(boolean value,String label){checks++;if(!value)throw new AssertionError(label);}
    private static int[] doublePixels(int[] a,int w,int h){
        int[] out=new int[w*h*4];
        for(int y=0;y<h*2;y++)for(int x=0;x<w*2;x++)out[y*w*2+x]=a[(y/2)*w+x/2];
        return out;
    }
    private static int[] halfPixels(int[] a,int w,int h){
        int[] out=new int[w*h/4];
        for(int y=0;y<h/2;y++)for(int x=0;x<w/2;x++){
            int i=2*y*w+2*x;out[y*(w/2)+x]=(a[i]+a[i+1]+a[i+w]+a[i+w+1]+2)/4;
        }return out;
    }
    private static CanRepeatability.Capture capture(String... frames)throws Exception{
        StringBuilder input=new StringBuilder();for(String f:frames)for(int i=0;i<3;i++)input.append(f).append('\n');
        return new CanRepeatability.Capture(CanLog.read(new StringReader(input.toString())));
    }
    private static CanRepeatability.Row group(CanRepeatability trials,String name){
        for(CanRepeatability.Row row:trials.rows)if(row.key.equals(name))return row;return null;
    }
    public static void main(String[] args)throws Exception{
        OemDiscovery.Summary oem=new OemDiscovery.Summary();
        expect(oem.families().isEmpty()&&oem.profile().startsWith("Unknown"),"empty OEM scan does not imply unsupported");
        oem.observe("com.nwd.kernel");oem.observe("com.nwd.backcar");oem.observe("com.softwinner.awlogsettings");
        expect(oem.profile().equals("NWD / Allwinner candidate"),"tentative vendor profile");
        expect(oem.roles().contains(OemDiscovery.Role.KERNEL)&&oem.roles().contains(OemDiscovery.Role.REVERSE_CAMERA),"OEM role hints");
        expect(!oem.roles().contains(OemDiscovery.Role.CAN_DECODER),"no inferred CAN availability");
        expect(OemDiscovery.radioCandidate("com.nwd.radio")&&OemDiscovery.radioCandidate("com.nwd.radioservice"),"OEM radio candidates");
        expect(!OemDiscovery.radioCandidate("com.nwdish.radio")&&!OemDiscovery.radioCandidate("com.example.radio")&&!OemDiscovery.radioCandidate(null),"reject unrelated radio packages");
        expect(OemDiscovery.roles("com.nwd.media.scanner").contains(OemDiscovery.Role.MEDIA),"media hint");
        expect(OemDiscovery.roles("com.hiworld.canbox").contains(OemDiscovery.Role.CAN_DECODER),"decoder name hint only");
        VehicleState oemState=new VehicleState();
        expect(oemState.read(VehicleState.Signal.SPEED,100)==null,"no OEM defaults or fabricated values");
        expect(oemState.put(VehicleState.Signal.SPEED,12,VehicleState.Source.OEM,100),"future verified OEM sample");
        expect(oemState.put(VehicleState.Signal.SPEED,10,VehicleState.Source.GPS,101)&&oemState.read(VehicleState.Signal.SPEED,101).source==VehicleState.Source.OEM,"OEM preferred over GPS estimate");
        expect(oemState.read(VehicleState.Signal.SPEED,5101).source==VehicleState.Source.GPS,"stale OEM falls back to GPS");
        expect(!VehicleState.demo().put(VehicleState.Signal.SPEED,12,VehicleState.Source.OEM,100),"OEM cannot enter demo");
        expect(oemState.invalidate(VehicleState.Signal.SPEED,VehicleState.Source.OEM,102)&&!oemState.put(VehicleState.Signal.SPEED,12,VehicleState.Source.OEM,102),"OEM invalidation watermark");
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
        CanReplay timeline=CanLog.read(new StringReader(
            "(1700000000.000) can0 7E8#04410C0FA0000000\n"
            +"(1700000000.125) can0 7E8#03410D2400000000\n"
            +"(1700000000.125) can1 7E8#03410D6300000000\n"
            +"(1700000000.250) can0 7E9#03410D3200000000\n"
            +"(1700000000.500) can0 7E8#04414236B0000000\n"
            +"(1700000000.400) can0 123#01\n"
            +"can0 7E8#0341058000000000\n"
            +"(1700000006.000) can0 123#02\n")).replay;
        expect(timeline.size()==6&&timeline.regressions==1&&timeline.untimed==1,"timestamped replay accounting");
        expect(timeline.at(1).elapsedMs==125&&timeline.durationMs()==6000,"epoch-relative exact milliseconds");
        expect(timeline.indexAt(-1)==-1&&timeline.indexAt(124)==0&&timeline.indexAt(125)==2,"time lookup and equal-time file order");
        expect(timeline.responders().size()==3,"distinct bus and ECU responders");
        expect(timeline.snapshot("can0 7E8",2,125).get(ObdSample.Metric.SPEED).obd.value==36,"responders isolated");
        expect(timeline.snapshot("can1 7E8",2,125).get(ObdSample.Metric.SPEED).obd.value==99,"separate bus isolated");
        expect(timeline.snapshot("can0 7E9",2,250).isEmpty(),"future frame not visible");
        expect(timeline.snapshot("can1 7E8",1,125).isEmpty(),"same-time future file position excluded");
        expect(timeline.snapshot("can0 7E8",4,500).get(ObdSample.Metric.MODULE_VOLTAGE).obd.value==14.0,"control-module voltage decoded");
        expect(timeline.snapshot("can0 7E8",4,5000).containsKey(ObdSample.Metric.RPM),"freshness inclusive boundary");
        expect(!timeline.snapshot("can0 7E8",4,5001).containsKey(ObdSample.Metric.RPM),"expired RPM excluded");
        expect(timeline.snapshot("can0 7E8",5,6000).isEmpty(),"stale candidates unknown");
        expect(timeline.csv().contains("OFFLINE_UNVERIFIED")&&!timeline.csv().contains("1700000000"),"relative timestamp CSV provenance");
        expect(ObdSample.decode(CanLog.parse("can0 7E8#034104FF00000000")).value==100.0,"engine load PID");
        expect(ObdSample.decode(CanLog.parse("can0 7E8#03412F8000000000")).value==128*100.0/255,"fuel level PID");
        expect(ObdSample.decode(CanLog.parse("can0 7E8#0341423600000000"))==null,"reject voltage length mismatch");
        expect(ObdSample.decode(CanLog.parse("can0 7E0#03410D2400000000"))==null,"reject request identifier");
        expect(ObdSample.decode(CanLog.parse("can0 7E8#037F011200000000"))==null,"reject negative response");
        expect(ObdSample.decode(CanLog.parse("can0 18DAF110#03410D2400000000"))==null,"reject unsupported extended OBD");
        expect(ObdSample.decode(CanLog.parse("can0 7E8#10414236B0000000"))==null,"reject multiframe OBD");
        expect(CanLog.read(new StringReader("(0) =bus 7E8#03410D2400000000")).replay.csv().contains("\"'=bus 7E8\""),"replay CSV formula escaped");
        CanReplay durationLimit=CanLog.read(new StringReader("(0) can0 123#00\n(86401) can0 123#01\n(1) can0 123#02")).replay;
        expect(durationLimit.limited&&durationLimit.size()==1&&durationLimit.omitted==2,"replay duration cap retains only prefix");
        CanReplay boundedReplay=new CanReplay();
        for(int i=0;i<=CanReplay.MAX_FRAMES;i++)boundedReplay.add(CanLog.parse("(1) can0 123#00"),null);
        expect(boundedReplay.limited&&boundedReplay.size()==CanReplay.MAX_FRAMES&&boundedReplay.omitted==1,"replay frame cap");
        CanLog.Result base=CanLog.read(new StringReader(
            "can0 123#8000\ncan0 123#8000\ncan0 123#8000\ncan0 123#8000\n"
            +"can0 123#AA\ncan1 123#00\ncan1 123#00\ncan1 123#00\n"
            +"can0 222#00\ncan0 333#01\ncan0 444#FF\ncan0 444#FF\ncan0 444#FF\n"));
        CanLog.Result changed=CanLog.read(new StringReader(
            "can0 123#1410\ncan0 123#1410\ncan0 123#1410\ncan0 123#0410\n"
            +"can0 123#000000\ncan1 123#00\ncan1 123#00\ncan1 123#00\n"
            +"can0 222#FF\ncan0 555#01\ncan0 444#FF\ncan0 444#FF\ncan0 444#FF\n"));
        CanComparison comparison=CanComparison.compare(base,changed);
        CanComparison.Row strongest=comparison.rows.get(0);
        expect(comparison.candidates==1&&strongest.key.equals("can0 123")&&strongest.dlc==2,"candidate group and ranking");
        expect(strongest.stableBits==3&&strongest.shiftedBits==1,"stable and shift bits separate");
        expect(CanComparison.Row.hex(strongest.rise).equals("0410")&&CanComparison.Row.hex(strongest.fall).equals("8000"),"byte mask rise and fall");
        expect(CanComparison.Row.hex(strongest.shift).equals("1000"),"nonconstant prevalence shift");
        expect(comparison.lowSample==1&&comparison.baselineOnly==2&&comparison.actionOnly==2,"one-sided DLC groups and low sample");
        expect(comparison.render("can1",true).contains("No matching groups"),"filter and bus isolation");
        expect(comparison.render("123",false).contains("can0 123 DLC 1")&&comparison.render("123",false).contains("can0 123 DLC 3"),"DLC lengths never merged");
        expect(comparison.csv("",true).contains("0410,8000,1000,3,1,1.000")&&!comparison.csv("",true).contains("can1 123"),"candidate CSV masks, filter and provenance");
        expect(comparison.csv("",false).contains("OFFLINE_UNVERIFIED"),"comparison cannot claim live data");
        expect(CanComparison.compare(base,base).candidates==0,"identical condition no candidates");
        expect(CanComparison.compare(changed,base).rows.get(0).fall[0]==4,"reverse conditions invert stable changes");
        expect(CanComparison.compare(CanLog.read(new StringReader("")),base).candidates==0,"empty baseline cannot create candidates");
        CanLog.Result formula=CanLog.read(new StringReader("=bus 123#00\n=bus 123#00\n=bus 123#00"));
        expect(CanComparison.compare(formula,formula).csv("",false).contains("\"'=bus 123\""),"comparison CSV formula escaped");
        base.limited=true;expect(CanComparison.compare(base,changed).summary().contains("IMPORT LIMITED"),"partial comparison captures disclosed");
        CanRepeatability.Capture baseline1=capture("can0 123#80","can0 456#00","can0 555#00","can0 666#00","can0 789#00");
        CanRepeatability.Capture action1=capture("can0 123#04","can0 456#01","can0 555#02","can0 666#01","can0 789#08");
        CanRepeatability.Capture baseline2=capture("can0 123#80","can0 456#00","can0 555#02","can0 789#00","can1 666#00");
        CanRepeatability.Capture action2=capture("can0 123#04","can0 456#00","can0 555#00","can0 789#08","can1 666#01");
        CanRepeatability.Capture control=capture("can0 123#00","can0 456#00");
        CanRepeatability trials=CanRepeatability.compare(baseline1,action1,baseline2,action2,control);
        CanRepeatability.Row repeat=group(trials,"can0 123");
        expect(trials.repeatGroups==2&&trials.matchedGroups==1,"repeated groups distinct from control matched");
        expect(CanComparison.Row.hex(repeat.rise).equals("04")&&CanComparison.Row.hex(repeat.fall).equals("80"),"same direction repeated masks");
        expect(CanComparison.Row.hex(repeat.controlMatch).equals("04")&&CanComparison.Row.hex(repeat.controlMismatch).equals("80"),"control holdout per bit");
        expect(CanComparison.Row.hex(group(trials,"can0 555").conflict).equals("02"),"opposite trial direction conflict");
        expect(CanComparison.Row.hex(group(trials,"can0 456").unrepeated).equals("01"),"valid second trial did not repeat");
        expect(CanComparison.Row.hex(group(trials,"can0 666").insufficient).equals("01")&&CanComparison.Row.hex(group(trials,"can1 666").insufficient).equals("01"),"different buses never merge");
        expect(CanComparison.Row.hex(group(trials,"can0 789").controlUnknown).equals("08"),"missing holdout group unknown");
        expect(CanRepeatability.compare(baseline1,action1,baseline2,action2,null).matchedGroups==0,"control absent never matched");
        expect(trials.render("",true).contains("can0 123")&&!trials.render("",true).contains("can0 555"),"repeated-only filter");
        expect(trials.csv("",true,true).contains("SYNTHETIC_UNVERIFIED")&&trials.csv("",false,false).contains("OFFLINE_UNVERIFIED"),"trial explicit export provenance");
        CanRepeatability.Capture few=new CanRepeatability.Capture(CanLog.read(new StringReader("can0 123#04")));
        expect(CanComparison.Row.hex(group(CanRepeatability.compare(baseline1,action1,baseline2,few,null),"can0 123").insufficient).equals("84"),"low sample cannot confirm repeat");
        CanRepeatability.Capture dlcOther=capture("can0 123#8000");
        expect(group(CanRepeatability.compare(baseline1,action1,dlcOther,dlcOther,null),"can0 123").repeatBits==0,"payload lengths never merge across trials");
        StringBuilder large=new StringBuilder();
        for(int i=0;i<CanLog.MAX_LINES+1;i++)large.append("can0 123#01020304\n");
        long started=System.nanoTime();CanLog.Result bounded=CanLog.read(new StringReader(large.toString()));
        expect(bounded.limited&&bounded.accepted==CanLog.MAX_LINES&&bounded.recent.size()==200,"bounded large import");
        expect(bounded.replay.sourceLimited&&bounded.replay.summary().contains("SOURCE IMPORT LIMITED"),"replay discloses truncated source import");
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
        expect(!CameraDiagnostics.viewerSignalTimeout(4999,1000,0,0),"viewer startup grace");
        expect(CameraDiagnostics.viewerSignalTimeout(6000,1000,0,0),"viewer no callback timeout");
        expect(CameraDiagnostics.viewerSignalTimeout(8000,1000,3000,3000),"viewer expired callback timeout");
        expect(CameraDiagnostics.viewerSignalTimeout(8000,1000,7900,3000),"viewer repeated buffer timeout");
        expect(!CameraDiagnostics.viewerSignalTimeout(8000,1000,7900,7800),"viewer retains fresh changing samples");

        VehicleSession.Profile profile=new VehicleSession.Profile("Egea bench",2.65,1.8,0.8);
        VehicleSession.Sample zero=new VehicleSession.Sample(0,0.0,800.0,0.0,VehicleSession.Gear.REVERSE);
        VehicleSession.Sample later=new VehicleSession.Sample(2200,6.0,null,-15.0,VehicleSession.Gear.FORWARD);
        VehicleSession session=new VehicleSession(profile,Arrays.asList(zero,later));
        VehicleSession round=VehicleSession.read(new StringReader(session.csv()));
        expect(round.csv().equals(session.csv()),"session CSV roundtrip");
        // Android SharedPreferences may add indentation after the last CSV newline.
        VehicleSession restored=VehicleSession.read(new StringReader(session.csv()+"    "));
        expect(restored.samples.size()==2&&restored.duration()==2200&&restored.profile.name.equals("Egea bench"),"restore session with XML terminal indentation");
        expect(round.profile.name.equals("Egea bench")&&round.profile.width==1.8,"session geometry");
        expect(round.duration()==2200&&round.latest(2199).timeMs==0,"latest sample binary search");
        expect(round.fresh(1000).gear==VehicleSession.Gear.REVERSE,"fresh at threshold");
        expect(round.fresh(1001).speed==null&&round.fresh(1001).gear==VehicleSession.Gear.UNKNOWN,"stale sample unknown");
        expect(round.fresh(2200).rpm==null&&round.fresh(2200).speed==6,"partial sample remains unknown");
        expect(round.fresh(-1).angle==null,"negative cursor unknown");
        expect(zero.guidance()&&later.guidance(),"valid low speed geometry");
        expect(!round.fresh(1900).guidance(),"stale guidance hidden");
        expect(!new VehicleSession.Sample(0,11.0,800.0,0.0,VehicleSession.Gear.REVERSE).guidance(),"high speed guidance hidden");
        expect(!new VehicleSession.Sample(0,0.0,800.0,0.0,VehicleSession.Gear.NEUTRAL).guidance(),"neutral guidance hidden");
        expect(!new VehicleSession.Sample(0,0.0,800.0,null,VehicleSession.Gear.REVERSE).guidance(),"unknown angle guidance hidden");
        expect(VehicleSession.demo(1800).csv().equals(VehicleSession.demo(1800).csv()),"deterministic demo");
        HistoryCoverage.Footprint recentTile=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(0,0,0),3000);
        HistoryCoverage.Footprint midTile=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(50,0,0),2250);
        HistoryCoverage.Footprint oldTile=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(100,0,0),1000);
        HistoryCoverage.Footprint olderOverlap=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(0,0,0),1500);
        HistoryCoverage.Footprint futureAge=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(120,0,0),5000);
        HistoryCoverage.Footprint unknownAge=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(0,0,0));
        HistoryCoverage.Result ageBands=HistoryCoverage.measureAt(Arrays.asList(recentTile,midTile,oldTile,olderOverlap,futureAge),3000,2000);
        expect(ageBands.newestIndex==0&&ageBands.ownerAt(0,0)==1,"timed newest capture wins even out of file order");
        expect(ageBands.drawOrder().equals(Arrays.asList(2,3,1,0)),"timed draw order matches ownership");
        expect(ageBands.ageBand(0)==0&&ageBands.ageBand(1)==1&&ageBands.ageBand(2)==2&&ageBands.ageBand(4)==-1,"three age bands and excluded future");
        expect(ageBands.ageCells[0]>0&&ageBands.ageCells[1]>0&&ageBands.ageCells[2]>0,"all age bands observed");
        expect(ageBands.ageCells[0]+ageBands.ageCells[1]+ageBands.ageCells[2]+ageBands.unknown==HistoryCoverage.GRID*HistoryCoverage.GRID,"age histogram partitions map");
        expect(ageBands.latest==ageBands.ageCells[0],"latest eligible capture counted");
        expect(HistoryCoverage.measureAt(Arrays.asList(recentTile,recentTile),3000,0).ownerAt(0,0)==2,"equal timestamps preserve input tie break");
        HistoryCoverage.Result noEligible=HistoryCoverage.measureAt(Arrays.asList(futureAge,unknownAge),3000,2000);
        expect(noEligible.newestIndex==-1&&noEligible.unknown==HistoryCoverage.GRID*HistoryCoverage.GRID,"no eligible tiles entirely unknown");
        expect(VehicleSession.demo(9000).gear==VehicleSession.Gear.FORWARD&&VehicleSession.demo(14400).gear==VehicleSession.Gear.REVERSE,"demo gear cycle");
        expect(VehicleSession.Profile.parse(profile.csv()).csv().equals(profile.csv()),"profile roundtrip");
        for(String bad:new String[]{
                session.csv().replace("offline session v1","offline session v2"),
                session.csv().replace("2200,","0,"),
                session.csv().replace("0,0.0,","1,0.0,"),
                session.csv().replace("6.0,,","NaN,,"),
                session.csv().replace("6.0,,","201.0,,"),
                session.csv().replace("800.0","9001.0"),
                session.csv().replace("-15.0","46.0"),
                session.csv().replace("FORWARD","INVALID"),
                session.csv().replace("2.65","Infinity"),
                session.csv().replace("Egea bench","=unsafe"),
                session.csv().replace("2200,","720001,"),
                session.csv().replace("time_ms","seconds"),
                session.csv().replace("2200,","    \n2200,"),
                session.csv()+"    invalid"
        }){
            boolean rejected=false;try{VehicleSession.read(new StringReader(bad));}catch(IllegalArgumentException|java.io.IOException e){rejected=true;}
            expect(rejected,"reject malformed session "+bad.substring(0,Math.min(50,bad.length())));
        }
        ArrayList<VehicleSession.Sample> mutable=new ArrayList<>();mutable.add(zero);
        VehicleSession immutable=new VehicleSession(profile,mutable);mutable.clear();
        expect(immutable.samples.size()==1,"session defensive copy");
        StringBuilder oversized=new StringBuilder();
        for(int i=0;i<=VehicleSession.MAX_CHARS;i++)oversized.append('X');
        boolean tooBig=false;try{VehicleSession.read(new StringReader(oversized.toString()));}catch(java.io.IOException e){tooBig=true;}
        expect(tooBig,"bounded session input");
        StringBuilder tooMany=new StringBuilder(VehicleSession.MAGIC+"\n"+profile.csv()+"\n"+VehicleSession.HEADER+"\n");
        for(int i=0;i<=VehicleSession.MAX_SAMPLES;i++)tooMany.append(i).append(",,,,UNKNOWN\n");
        boolean rejectedCount=false;try{VehicleSession.read(new StringReader(tooMany.toString()));}catch(IllegalArgumentException e){rejectedCount=true;}
        expect(rejectedCount,"bounded sample count");
        // Known radial distortion and independent (held-out) line groups.
        for(double k:new double[]{-0.22,0.18,0}){
            double[] marks=LensModel.demoPoints(800,600,k);
            LensModel.Fit lens=LensModel.fit(marks,800,600);
            expect(lens.accepted(),"lens synthetic fit k="+k+" reason="+lens.reason);
            expect(Math.abs(lens.k-k)<0.002,"recover known lens coefficient "+k);
            expect(lens.trainAfter<0.0001&&lens.testAfter<0.0001,"fit and holdout residuals "+k);
            System.out.printf(java.util.Locale.US,"Synthetic lens k=%+.2f fitted=%+.4f holdout RMS %.3f -> %.3f px%n",
                    k,lens.k,lens.testBefore*LensModel.radius(800,600),lens.testAfter*LensModel.radius(800,600));
        }
        double[] corrupted=LensModel.demoPoints(800,600,-0.22);
        corrupted[4*6+3]+=35;
        expect(!LensModel.fit(corrupted,800,600).accepted(),"reject corrupted holdout line");
        double[] invalid=LensModel.demoPoints(800,600,-0.22);invalid[0]=Double.NaN;
        expect(!LensModel.fit(invalid,800,600).accepted(),"reject nonfinite lens clicks");
        expect(!LensModel.fit(new double[36],800,600).accepted(),"reject degenerate lens geometry");
        expect(!LensModel.fit(new double[6],800,600).accepted(),"require six complete lines");
        double[] parallel=LensModel.demoPoints(800,600,-0.22);
        System.arraycopy(parallel,24,parallel,30,6);
        expect(!LensModel.fit(parallel,800,600).accepted(),"reject parallel holdout lines");
        for(double k:new double[]{-0.35,-0.2,0,0.2,0.35}){
            double[] u=LensModel.correct(0.6,0.5,k);double factor=LensModel.inverseScale(u[0]*u[0]+u[1]*u[1],k);
            expect(Math.abs(u[0]*factor-0.6)<1e-9&&Math.abs(u[1]*factor-0.5)<1e-9,"inverse radial roundtrip "+k);
            int[] flat=new int[64*48];Arrays.fill(flat,0xffabcdef);
            expect(Arrays.equals(flat,LensModel.rectify(flat,64,48,k)),"safe border and constant remap "+k);
        }
        int[] colors=new int[64*48];for(int i=0;i<colors.length;i++)colors[i]=0xff000000|(i&0xffffff);
        expect(Arrays.equals(colors,LensModel.rectify(colors,64,48,0)),"identity remap");
        expect(!LensModel.validK(Double.NaN)&&!LensModel.validK(0.36),"reject invalid lens coefficients");
        boolean invalidRemap=false;try{LensModel.rectify(colors,64,48,0.36);}catch(IllegalArgumentException ex){invalidRemap=true;}
        expect(invalidRemap,"bounded remap coefficient");
        int[] after=RigidMotion.syntheticView(texture,96,96,known);
        long t0=System.nanoTime();
        MotionQuality.Result multi=MotionQuality.estimate(texture,after,96,96,12,doublePixels(texture,96,96),doublePixels(after,96,96));
        expect(multi!=null,"multiscale demo accepted");
        expect(Math.abs(multi.pose.x-6)<=1&&Math.abs(multi.pose.y+4)<=1&&Math.abs(multi.pose.yaw-6)<=1,"multiscale demo pose");
        expect(multi.inliers>=0.70&&multi.regions>=6,"spatial agreement gate");
        System.out.printf(java.util.Locale.US,"Multi-scale pose %.1f/%.1f/%.1f, %.1f%% agreement, %d/9 regions, %d ms (host)%n",
                multi.pose.x,multi.pose.y,multi.pose.yaw,100*multi.inliers,multi.regions,(System.nanoTime()-t0)/1000000);
        int[] damaged=doublePixels(after,96,96);
        for(int yy=0;yy<192;yy++)for(int xx=96;xx<192;xx++)damaged[yy*192+xx]=0;
        expect(MotionQuality.estimate(texture,after,96,96,12,doublePixels(texture,96,96),damaged)==null,"reject inconsistent fine-scale regions");
        expect(MotionQuality.estimate(new int[96*96],new int[96*96],96,96,12,new int[192*192],new int[192*192])==null,"reject blank multiscale match");
        expect(MotionQuality.estimate(texture,after,96,96,12,new int[1],new int[1])==null,"reject invalid fine data");
        int[] fineReference=RigidMotion.texture(192,192);
        int[] fineShifted=RigidMotion.syntheticView(fineReference,192,192,new RigidMotion.Pose(12.5,-7.5,5.5));
        MotionQuality.Result fractional=MotionQuality.estimate(halfPixels(fineReference,192,192),halfPixels(fineShifted,192,192),96,96,12,fineReference,fineShifted);
        expect(fractional!=null,"fractional pose accepted");
        expect(Math.abs(fractional.pose.x-6.25)<0.24&&Math.abs(fractional.pose.y+3.75)<0.24&&Math.abs(fractional.pose.yaw-5.5)<0.49,"recover fractional translation and yaw");
        HistoryCoverage.Footprint one=new HistoryCoverage.Footprint(100,100,new RigidMotion.Pose(0,0,0));
        HistoryCoverage.Footprint two=new HistoryCoverage.Footprint(100,100,new RigidMotion.Pose(80,0,0));
        HistoryCoverage.Result cover=HistoryCoverage.measure(Arrays.asList(one,two));
        expect(cover.ownerAt(40,0)==2,"newest footprint owns the overlap");
        expect(cover.ownerAt(-30,0)==1&&cover.ownerAt(140,0)==0,"historical and unknown footprint are distinct");
        expect(cover.latest>0&&cover.older>0&&cover.unknown>0&&cover.latest+cover.older+cover.unknown==HistoryCoverage.GRID*HistoryCoverage.GRID,"coverage counts partition fitted map");
        HistoryCoverage.Result rotated=HistoryCoverage.measure(Arrays.asList(new HistoryCoverage.Footprint(100,20,new RigidMotion.Pose(0,0,90))));
        expect(rotated.ownerAt(0,40)==1&&rotated.ownerAt(40,0)==0,"rotated footprint ownership");
        expect(HistoryCoverage.measure(Arrays.asList(one,one)).older==0,"identical latest footprint replaces older");
        VisionProfile.Ground ground=new VisionProfile.Ground(4.0/3,3,5,new double[]{.1,.2,.9,.2,.8,.9,.2,.9});
        VisionProfile.Ground restoredGround=VisionProfile.ground(ground.encode());
        expect(ground.sameGeometry(restoredGround)&&restoredGround.size().width==240&&restoredGround.size().height==400,"ground profile portable round trip");
        float[] actual=restoredGround.corners(800,600);
        expect(Math.abs(actual[0]-80)<.01&&Math.abs(actual[1]-120)<.01,"normalized corners restored at target dimensions");
        boolean aspectRejected=false;try{restoredGround.corners(800,800);}catch(IllegalArgumentException ex){aspectRejected=true;}
        expect(aspectRejected,"ground aspect mismatch rejected");
        VisionProfile.Ground different=new VisionProfile.Ground(4.0/3,3,5,new double[]{.12,.2,.9,.2,.8,.9,.2,.9});
        expect(!ground.sameGeometry(different),"different ground calibration cannot be mixed");
        VisionProfile.Lens lensBackup=new VisionProfile.Lens(-.22,4.0/3,.012,.001,.010,.001);
        VisionProfile.Lens lensRestored=VisionProfile.lens(lensBackup.encode());
        expect(lensRestored.k==-.22&&lensRestored.compatible(800,600)&&!lensRestored.compatible(800,800),"lens backup round trip and aspect gate");
        for(String invalidProfile:new String[]{ground.encode().replace("v1","v2"),ground.encode().replace(",0.1,",",NaN,"),ground.encode().replace(",0.9,0.2",",0.2,0.9"),ground.encode()+"extra",lensBackup.encode()}){
            boolean rejected=false;try{VisionProfile.ground(invalidProfile);}catch(IllegalArgumentException ex){rejected=true;}
            expect(rejected,"reject invalid or wrong-type ground backup");
        }
        boolean badLens=false;try{VisionProfile.lens(lensBackup.encode().replace(",-0.22,",",0.9,"));}catch(IllegalArgumentException ex){badLens=true;}
        expect(badLens,"reject lens coefficient outside allowed range");
        boolean badResidual=false;try{new VisionProfile.Lens(-.22,4.0/3,.012,.001,.010,.009);}catch(IllegalArgumentException ex){badResidual=true;}
        expect(badResidual,"reject lens with unacceptable residual");
        boolean tooLongProfile=false;try{VisionProfile.read(new StringReader("x".repeat(VisionProfile.MAX_CHARS+1)));}catch(java.io.IOException ex){tooLongProfile=true;}
        expect(tooLongProfile,"bounded portable profile input");
        VehicleState platform=new VehicleState();
        expect(!platform.put(VehicleState.Signal.SPEED,10,VehicleState.Source.DEMO,100),"platform isolates demo");
        expect(platform.put(VehicleState.Signal.SPEED,20,VehicleState.Source.GPS,100),"GPS input");
        expect(platform.put(VehicleState.Signal.SPEED,22,VehicleState.Source.CAN,110),"CAN input");
        expect(platform.read(VehicleState.Signal.SPEED,120).source==VehicleState.Source.CAN,"source priority");
        expect(platform.read(VehicleState.Signal.SPEED,5111)==null,"all stale");
        float[] groundQuad={0,0,200,0,200,200,0,200};
        ArrayList<GroundCheck.Point> refs=new ArrayList<>();
        refs.add(new GroundCheck.Point(50,50,0.5,0.5));refs.add(new GroundCheck.Point(150,50,1.5,0.5));refs.add(new GroundCheck.Point(100,150,1.0,1.5));
        GroundCheck.Result exact=GroundCheck.evaluate(groundQuad,2,2,refs);
        expect(exact.count==3&&exact.max<1e-6,"held-out exact measured points");
        refs.set(2,new GroundCheck.Point(100,150,1.0,1.6));
        GroundCheck.Result error=GroundCheck.evaluate(groundQuad,2,2,refs);
        expect(Math.abs(error.max-.1)<1e-6&&Math.abs(error.rms-.1/Math.sqrt(3))<1e-6,"held-out metric residual");
        expect(error.report.contains("100.0 mm"),"metric report in mm");
        for(GroundCheck.Point bad:new GroundCheck.Point[]{new GroundCheck.Point(0,0,0.1,0.1),new GroundCheck.Point(250,100,1,1),new GroundCheck.Point(50,50,0.4,0.4),new GroundCheck.Point(20,20,Double.NaN,0.2)}){
            boolean rejected=false;try{GroundCheck.validate(groundQuad,2,2,bad,refs);}catch(IllegalArgumentException ex){rejected=true;}
            expect(rejected,"invalid checkpoint rejected");
        }
        boolean tooFew=false;try{GroundCheck.evaluate(groundQuad,2,2,refs.subList(0,2));}catch(IllegalArgumentException ex){tooFew=true;}
        expect(tooFew,"minimum holdout samples");
        VisionBenchmark.Result bench=VisionBenchmark.run();
        System.out.println(bench.report);
        expect(bench.frames.size()==5,"synthetic ordered sequence placed all five frames");
        expect(bench.maxErrorPx<=4&&bench.maxYawError<=1.5,"synthetic cumulative pose drift within test bounds");
        System.out.printf(java.util.Locale.US,"Synthetic sequence max position error %.2f px, yaw error %.2f°, %d/5 placed%n",bench.maxErrorPx,bench.maxYawError,bench.frames.size());
        HistoryCoverage.Footprint expired=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(0,0,0),0);
        HistoryCoverage.Footprint valid=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(60,0,0),2000);
        HistoryCoverage.Footprint future=new HistoryCoverage.Footprint(40,40,new RigidMotion.Pose(120,0,0),5000);
        HistoryCoverage.Result timedCoverage=HistoryCoverage.measureAt(Arrays.asList(expired,valid,future,one),3000,1000);
        expect(!timedCoverage.includes(0)&&timedCoverage.includes(1)&&!timedCoverage.includes(2)&&!timedCoverage.includes(3),"time mask excludes expired, future and unknown timestamps");
        expect(timedCoverage.ownerAt(0,0)==0&&timedCoverage.ownerAt(60,0)==2&&timedCoverage.ownerAt(120,0)==0,"unknown age never creates coverage");
        expect(VehicleSession.demo(9000).speed.equals(com.vehicortex.vehicle.VehicleReplay.at(9000).value(VehicleState.Signal.SPEED)),"shared synthetic speed");
        int[] exposureRef=RigidMotion.texture(192,192),exposureLow=ExposureBenchmark.low(exposureRef);
        int[] exposureClean=RigidMotion.syntheticView(exposureRef,192,192,new RigidMotion.Pose(12.5,-7.5,5.5));
        for(double[] exposureTransform:new double[][]{{.70,-18},{1.40,12}}){
            int[] altered=ExposureBenchmark.apply(exposureClean,exposureTransform[0],exposureTransform[1]),alteredLow=ExposureBenchmark.low(altered);
            expect(MotionQuality.estimate(exposureLow,alteredLow,96,96,12,exposureRef,altered)==null,"standard rejects severe synthetic exposure");
            MotionQuality.Result recovered=ExposureMotion.estimate(exposureLow,alteredLow,96,96,12,exposureRef,altered);
            expect(recovered!=null&&recovered.method.equals("GAIN_OFFSET"),"experimental gain recovery branch");
            expect(Math.hypot(recovered.pose.x-6.25,recovered.pose.y+3.75)<.5&&Math.abs(recovered.pose.yaw-5.5)<.6,"known exposure pose recovered");
        }
        expect(ExposureMotion.estimate(exposureLow,exposureLow,96,96,12,exposureRef,new int[192*192])==null,"inconsistent scales rejected");
        expect(ExposureMotion.estimate(exposureLow,new int[96*96],96,96,12,exposureRef,new int[192*192])==null,"flat exposure rejected");
        String exposureReport=ExposureBenchmark.run();System.out.println(exposureReport);
        expect(exposureReport.contains("Experimental accepted valid 6/6 | adversarial accepted 0/4"),"synthetic exposure challenge outcomes");
        String stress=VisionStress.run();
        System.out.println(stress);
        expect(stress.contains("clean fractional")&&stress.contains("half occluded")&&stress.contains("unrelated noise"),"synthetic challenge matrix");
        expect(stress.substring(stress.indexOf("brightness +32 ["),stress.indexOf("noise +/-15 [")).contains("verified: ACCEPT"),"bounded illumination offset recovery");
        expect(stress.substring(stress.indexOf("half occluded ["),stress.indexOf("flat [")).contains("verified: REJECT"),"occlusion remains rejected");
        expect(stress.contains("flat [adversarial/reject preferred]")&&stress.substring(stress.indexOf("flat ["),stress.indexOf("unrelated noise [")).contains("verified: REJECT"),"flat challenge rejects");
        int[] adaptiveRef=RigidMotion.texture(AdaptiveBenchmark.SIDE,AdaptiveBenchmark.SIDE);
        int[] adaptiveLow=ExposureBenchmark.low(adaptiveRef);
        for(AdaptiveBenchmark.Challenge challenge:AdaptiveBenchmark.challenges(adaptiveRef)){
            AdaptiveMotion.Outcome feature=AdaptiveMotion.features(adaptiveRef,challenge.image,192,192,false);
            AdaptiveMotion.Outcome hybrid=AdaptiveMotion.estimate(adaptiveLow,ExposureBenchmark.low(challenge.image),96,96,12,adaptiveRef,challenge.image,false);
            expect((feature.motion!=null)==challenge.valid,"feature challenge "+challenge.name);
            expect((hybrid.motion!=null)==challenge.valid,"integrated match "+challenge.name);
            expect(!hybrid.detail.isEmpty(),"match diagnostic "+challenge.name);
            if(challenge.valid){
                expect(Math.hypot(hybrid.motion.pose.x*2-challenge.x,hybrid.motion.pose.y*2-challenge.y)<2.0&&Math.abs(hybrid.motion.pose.yaw-challenge.yaw)<1.0,"integrated pose accuracy "+challenge.name);
                expect(hybrid.motion.method.equals("FEATURE_RANSAC"),"feature recovery used "+challenge.name);
            }
        }
        int[] directImage=RigidMotion.syntheticView(adaptiveRef,192,192,new RigidMotion.Pose(12.5,-7.5,5.5));
        AdaptiveMotion.Outcome direct=AdaptiveMotion.estimate(adaptiveLow,ExposureBenchmark.low(directImage),96,96,12,adaptiveRef,directImage,false);
        expect(direct.motion!=null&&Math.hypot(direct.motion.pose.x*2-12.5,direct.motion.pose.y*2+7.5)<2&&Math.abs(direct.motion.pose.yaw-5.5)<1,"direct registration preserved");
        expect(AdaptiveMotion.estimate(null,adaptiveLow,96,96,12,adaptiveRef,directImage,false).motion==null,"invalid adaptive input");
        expect(AdaptiveMotion.features(adaptiveRef,new int[1],192,192,false).motion==null,"invalid feature input");
        String adaptiveReport=AdaptiveBenchmark.run();System.out.println(adaptiveReport);
        expect(adaptiveReport.contains("Accepted valid 5/5 | adversarial accepted 0/7"),"synthetic adaptive benchmark outcomes");
        System.out.println("PASS: "+checks+" offline core checks");
    }
}
