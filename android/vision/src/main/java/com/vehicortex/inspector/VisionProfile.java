package com.vehicortex.inspector;

import java.io.*;

/** Versioned portable geometry, without photos, device identifiers or physical-calibration claims. */
final class VisionProfile {
    static final int MAX_CHARS=4096;
    private static final String GROUND="# Vehicortex ground profile v1",LENS="# Vehicortex lens profile v1";
    private static boolean aspectValid(double aspect){return GroundPlane.finite(aspect)&&aspect>=0.05&&aspect<=20;}
    private static boolean aspectMatches(double aspect,int w,int h){return w>1&&h>1&&Math.abs(aspect/((double)w/h)-1)<=.01;}
    static final class Ground {
        final double aspect,width,depth;
        private final double[] coordinates;
        Ground(double aspect,double width,double depth,double[] points){
            if(!aspectValid(aspect)||points==null||points.length!=8)throw new IllegalArgumentException("Invalid ground profile");
            GroundPlane.output(width,depth);
            for(double value:points)if(!GroundPlane.finite(value)||value<0||value>1)throw new IllegalArgumentException("Invalid normalized corner");
            this.aspect=aspect;this.width=width;this.depth=depth;coordinates=points.clone();
            // Validate scale-independent topology; actual-size validation is repeated on application.
            float[] normalized=new float[8];for(int i=0;i<8;i++)normalized[i]=(float)(1000*coordinates[i]);
            if(!VisionMath.clockwiseConvex(normalized))throw new IllegalArgumentException("Invalid ground quadrilateral");
        }
        String encode(){
            StringBuilder out=new StringBuilder(GROUND).append("\nground,").append(aspect).append(',').append(width).append(',').append(depth);
            for(double n:coordinates)out.append(',').append(n);return out.toString();
        }
        boolean sameGeometry(Ground other){
            if(other==null||Math.abs(Math.log(aspect/other.aspect))>Math.log(1.01)||width!=other.width||depth!=other.depth)return false;
            for(int i=0;i<8;i++)if(Math.abs(coordinates[i]-other.coordinates[i])>.0005)return false;
            return true;
        }
        GroundPlane.Size size(){return GroundPlane.output(width,depth);}
        float[] corners(int w,int h){
            if(!aspectMatches(aspect,w,h))throw new IllegalArgumentException("Image aspect ratio differs");
            float[] p=new float[8];for(int i=0;i<8;i++)p[i]=(float)(coordinates[i]*(i%2==0?w:h));
            if(!VisionMath.clockwiseConvex(p))throw new IllegalArgumentException("Invalid image quadrilateral");
            return p;
        }
    }
    static final class Lens {
        final double k,aspect,fitBefore,fitAfter,holdBefore,holdAfter;
        Lens(double k,double aspect,double a,double b,double c,double d){
            if(!LensModel.validK(k)||Math.abs(k)>=LensModel.LIMIT-.003||!aspectValid(aspect))throw new IllegalArgumentException("Invalid lens profile");
            for(double v:new double[]{a,b,c,d})if(!GroundPlane.finite(v)||v<0||v>1)throw new IllegalArgumentException("Invalid line residual");
            if(b>.007||d>.007||b>a+1e-6||d>c+.0015||(c>.007&&d>.70*c))throw new IllegalArgumentException("Line validation failed");
            this.k=k;this.aspect=aspect;fitBefore=a;fitAfter=b;holdBefore=c;holdAfter=d;
        }
        String encode(){return LENS+"\nlens,"+k+","+aspect+","+fitBefore+","+fitAfter+","+holdBefore+","+holdAfter;}
        boolean compatible(int w,int h){return aspectMatches(aspect,w,h);}
    }
    private static String[] row(String text,String magic,String type,int count){
        if(text==null||text.length()>MAX_CHARS)throw new IllegalArgumentException("Profile too large or missing");
        String[] lines=text.split("\\r?\\n",-1);
        if(lines.length==3&&lines[2].matches("[ \\t]*"))lines=new String[]{lines[0],lines[1]};
        if(lines.length!=2||!lines[0].equals(magic))throw new IllegalArgumentException("Unsupported profile type or version");
        String[] v=lines[1].split(",",-1);
        if(v.length!=count||!v[0].equals(type))throw new IllegalArgumentException("Malformed profile");return v;
    }
    static Ground ground(String text){
        String[] v=row(text,GROUND,"ground",12);double[] p=new double[8];
        for(int i=0;i<8;i++)p[i]=Double.parseDouble(v[i+4]);
        return new Ground(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),p);
    }
    static Lens lens(String text){
        String[] v=row(text,LENS,"lens",7);
        return new Lens(Double.parseDouble(v[1]),Double.parseDouble(v[2]),Double.parseDouble(v[3]),Double.parseDouble(v[4]),Double.parseDouble(v[5]),Double.parseDouble(v[6]));
    }
    static String read(Reader reader)throws IOException{
        char[] buffer=new char[512];StringBuilder data=new StringBuilder();int n;
        while((n=reader.read(buffer))!=-1){if(data.length()+n>MAX_CHARS)throw new IOException("Profile exceeds size limit");data.append(buffer,0,n);}
        return data.toString();
    }
}
