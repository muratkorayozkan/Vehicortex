package com.vehicortex.inspector;

import java.util.Locale;

/** Standard Mode 01 positive-response candidates, not a verified ECU or live signal. */
final class ObdSample {
    enum Metric {
        RPM(0x0c,"RPM","rpm",2), SPEED(0x0d,"speed","km/h",0),
        COOLANT(0x05,"coolant","°C",0), THROTTLE(0x11,"throttle","%",1),
        LOAD(0x04,"engine load","%",1), FUEL(0x2f,"fuel level","%",1),
        MODULE_VOLTAGE(0x42,"control module voltage","V",3);
        final int pid,decimals; final String label,unit;
        Metric(int pid,String label,String unit,int decimals){
            this.pid=pid;this.label=label;this.unit=unit;this.decimals=decimals;
        }
    }
    final Metric metric;
    final double value;
    private ObdSample(Metric metric,double value){this.metric=metric;this.value=value;}
    String display(){return String.format(Locale.ROOT,"%."+metric.decimals+"f %s",value,metric.unit);}
    static ObdSample decode(CanLog.Frame f){
        // 11-bit ISO-TP single frame only; never guess extended/multiframe/proprietary payloads.
        if(f==null||f.id.length()!=3||f.data.length<4)return null;
        int id=Integer.parseInt(f.id,16);
        if(id<0x7e8||id>0x7ef)return null;
        byte[] d=f.data;int len=d[0]&255;
        if(len<3||len>7||len>d.length-1||(d[1]&255)!=0x41)return null;
        int pid=d[2]&255,a=d[3]&255;
        switch(pid){
            case 0x0c:return len==4?new ObdSample(Metric.RPM,(a*256+(d[4]&255))/4.0):null;
            case 0x0d:return len==3?new ObdSample(Metric.SPEED,a):null;
            case 0x05:return len==3?new ObdSample(Metric.COOLANT,a-40):null;
            case 0x11:return len==3?new ObdSample(Metric.THROTTLE,a*100.0/255):null;
            case 0x04:return len==3?new ObdSample(Metric.LOAD,a*100.0/255):null;
            case 0x2f:return len==3?new ObdSample(Metric.FUEL,a*100.0/255):null;
            case 0x42:return len==4?new ObdSample(Metric.MODULE_VOLTAGE,(a*256+(d[4]&255))/1000.0):null;
            default:return null;
        }
    }
}
