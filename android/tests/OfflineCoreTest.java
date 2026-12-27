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
        System.out.println("PASS: "+checks+" offline core checks");
    }
}
