package com.hearme.app;

// Deterministic synthetic signal checks; not speech-recognition validation.
public final class MixedAudioEnhancerTest {
    private static void check(boolean b, String m) { if (!b) throw new AssertionError(m); }
    private static double tone(float[] a, int start, int end, double hz) {
        double s=0,c=0;
        for(int i=start;i<end;i++) {
            s+=a[i]*Math.sin(2*Math.PI*hz*i/16000);
            c+=a[i]*Math.cos(2*Math.PI*hz*i/16000);
        }
        return 2*Math.hypot(s,c)/(end-start);
    }
    public static void main(String[] args) {
        float[] x = new float[32768];
        float[] vad = new float[64];
        for (int i=0;i<x.length;i++) {
            boolean speech=i>=8192 && i<24576;
            x[i]=(float)(0.12*Math.sin(2*Math.PI*250*i/16000)
                    +(speech?0.25*Math.sin(2*Math.PI*1000*i/16000):0));
            vad[i/512]=speech?0.95f:0.02f;
        }
        float[] y=MixedAudioEnhancer.reduce(x,vad);
        check(y!=x && y.length==x.length,"length or no enhancement");
        for(float v:y) check(Float.isFinite(v)&&Math.abs(v)<=1,"finite bounds");
        check(tone(y,10240,22528,250)<0.95*tone(x,10240,22528,250),"background tone not reduced");
        check(tone(y,10240,22528,1000)>0.90*tone(x,10240,22528,1000),"speech-like tone attenuated too much");
        java.util.Arrays.fill(vad,0.95f);
        check(MixedAudioEnhancer.reduce(x,vad)==x,"no noise sample must bypass");
        vad[0]=Float.NaN;
        check(MixedAudioEnhancer.reduce(x,vad)==x,"invalid VAD must bypass");
        System.out.println("MixedAudioEnhancer synthetic checks passed");
    }
}
