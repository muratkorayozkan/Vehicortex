package com.vehicortex.inspector;

/** Reusable image-to-ground perspective geometry; no vehicle or camera assumptions. */
final class GroundPlane {
    static final int PIXELS_PER_METRE=80, MAX_SIDE=480;
    static final class Size {
        final int width,height; final boolean measured;
        Size(int width,int height,boolean measured){this.width=width;this.height=height;this.measured=measured;}
    }
    static Size output(double widthM,double depthM){
        if(widthM==0&&depthM==0)return new Size(384,384,false);
        if(!finite(widthM)||!finite(depthM)||widthM<1||widthM>6||depthM<1||depthM>6)
            throw new IllegalArgumentException("Both measured dimensions must be 1–6 m, or both 0.");
        // Multiples of four permit uniformly scaled motion matching.
        return new Size(4*(int)Math.round(widthM*PIXELS_PER_METRE/4.0),4*(int)Math.round(depthM*PIXELS_PER_METRE/4.0),true);
    }
    static boolean finite(double x){return !Double.isNaN(x)&&!Double.isInfinite(x);}
    /** Homography (row-major), maps source pixels to destination pixels. */
    static double[] homography(float[] src,float[] dst){
        if(!VisionMath.clockwiseConvex(src)||!VisionMath.clockwiseConvex(dst))return null;
        double[][] a=new double[8][9];
        for(int i=0;i<4;i++){
            double x=src[2*i],y=src[2*i+1],u=dst[2*i],v=dst[2*i+1];
            a[2*i]=new double[]{x,y,1,0,0,0,-u*x,-u*y,u};
            a[2*i+1]=new double[]{0,0,0,x,y,1,-v*x,-v*y,v};
        }
        for(int col=0;col<8;col++){
            int pivot=col;
            for(int row=col+1;row<8;row++)if(Math.abs(a[row][col])>Math.abs(a[pivot][col]))pivot=row;
            if(Math.abs(a[pivot][col])<1e-9)return null;
            double[] tmp=a[pivot];a[pivot]=a[col];a[col]=tmp;
            double factor=a[col][col];
            for(int j=col;j<=8;j++)a[col][j]/=factor;
            for(int row=0;row<8;row++)if(row!=col){
                double f=a[row][col];for(int j=col;j<=8;j++)a[row][j]-=f*a[col][j];
            }
        }
        double[] h=new double[9];h[8]=1;
        for(int i=0;i<8;i++){h[i]=a[i][8];if(!finite(h[i]))return null;}
        // Reject a projective pole in the selected patch.
        double sign=0;
        for(int i=0;i<4;i++){
            double w=h[6]*src[2*i]+h[7]*src[2*i+1]+h[8];
            if(Math.abs(w)<1e-7||!finite(w)||(sign!=0&&w*sign<0))return null;sign=w;
        }
        return h;
    }
    static double[] project(double[] h,double x,double y){
        double w=h[6]*x+h[7]*y+h[8];
        if(!finite(w)||Math.abs(w)<1e-9)return null;
        return new double[]{(h[0]*x+h[1]*y+h[2])/w,(h[3]*x+h[4]*y+h[5])/w};
    }
}
