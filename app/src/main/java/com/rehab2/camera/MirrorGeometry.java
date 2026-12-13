package com.rehab2.camera;

/** Geometry for a Camera2 TextureView, whose producer already rotates the sensor
 * and mirrors the front lens. Only display rotation remains for the view matrix.
 * Camera preview contract: developer.android.com/media/camera/camera2/camera-preview
 */
public final class MirrorGeometry {
    private MirrorGeometry() {}
    public static final class Transform {
        public final float unscaleX, unscaleY, fillScale;
        public final int displayCorrection;
        Transform(float x, float y, float fill, int turn) {
            unscaleX=x; unscaleY=y; fillScale=fill; displayCorrection=turn;
        }
    }
    private static void quarterTurn(int degrees) {
        if (degrees < 0 || degrees >= 360 || degrees % 90 != 0)
            throw new IllegalArgumentException("Quarter-turn required");
    }
    private static void dimensions(int w,int h) {
        if(w<=0||h<=0)throw new IllegalArgumentException("Positive dimensions required");
    }
    public static Transform texture(int viewWidth,int viewHeight,int bufferWidth,int bufferHeight,
                                    int sensorDegrees,int displayDegrees) {
        dimensions(viewWidth,viewHeight); dimensions(bufferWidth,bufferHeight);
        quarterTurn(sensorDegrees); quarterTurn(displayDegrees);
        int naturalWidth=sensorDegrees%180==0?bufferWidth:bufferHeight;
        int naturalHeight=sensorDegrees%180==0?bufferHeight:bufferWidth;
        int uprightWidth=displayDegrees%180==0?naturalWidth:naturalHeight;
        int uprightHeight=displayDegrees%180==0?naturalHeight:naturalWidth;
        float fill=Math.max((float)viewWidth/uprightWidth,(float)viewHeight/uprightHeight);
        return new Transform((float)naturalWidth/viewWidth,(float)naturalHeight/viewHeight,
            fill,-displayDegrees);
    }
    /** Fraction retained by center-crop; choose aspect before pixel count. */
    public static double retained(int viewWidth,int viewHeight,int width,int height,int sensor,int display) {
        Transform t=texture(viewWidth,viewHeight,width,height,sensor,display);
        return (double)viewWidth*viewHeight/(width*(double)height*t.fillScale*t.fillScale);
    }
    public static int select(int viewWidth,int viewHeight,int[][] sizes,int sensor,int display) {
        dimensions(viewWidth,viewHeight);quarterTurn(sensor);quarterTurn(display);
        int best=-1;double score=-1;long pixels=0;
        for(int i=0;i<sizes.length;i++) {
            int w=sizes[i][0],h=sizes[i][1];long area=(long)w*h;
            if(w<=0||h<=0||Math.max(w,h)>1920||Math.min(w,h)>1080)continue;
            double candidate=retained(viewWidth,viewHeight,w,h,sensor,display);
            if(candidate>score+1e-6||(Math.abs(candidate-score)<=1e-6&&area>pixels)) {
                best=i;score=candidate;pixels=area;
            }
        }
        return best;
    }
}
