package com.hearme.app;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** The original launcher art and the approved purple script wordmark, animated independently. */
final class PremiumSplashView extends View {
    private final Bitmap logo;
    private final Bitmap wordmark;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private ValueAnimator animator;
    private float progress;

    PremiumSplashView(Context context) {
        super(context);
        logo = cleanLogo(BitmapFactory.decodeResource(getResources(), R.drawable.voxsila_launcher_source));
        wordmark = BitmapFactory.decodeResource(getResources(), R.drawable.voxsila_premium_wordmark);
        setContentDescription("VoxSila");
    }

    // Keep the original colored V, waveform and chat bubble. Only normalize
    // the white launcher tile to the white splash and remove the tiny corner artifact.
    private static Bitmap cleanLogo(Bitmap original) {
        if (original == null) return null;
        Bitmap copy = original.copy(Bitmap.Config.ARGB_8888, true);
        if (copy == null) return original;
        int w = copy.getWidth(), h = copy.getHeight();
        int[] p = new int[w*h];
        copy.getPixels(p, 0, w, 0, 0, w, h);
        for (int y=0; y<h; y++) for (int x=0; x<w; x++) {
            int i=y*w+x, c=p[i];
            int r=Color.red(c), g=Color.green(c), b=Color.blue(c);
            int min=Math.min(r,Math.min(g,b)), max=Math.max(r,Math.max(g,b));
            if ((min>232 && max-min<15) || (x<w*0.16f && y<h*0.16f))
                p[i]=Color.WHITE;
        }
        copy.setPixels(p,0,w,0,0,w,h);
        return copy;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1300L);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> { progress=(float)a.getAnimatedValue(); invalidate(); });
        animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) { animator.cancel(); animator = null; }
        super.onDetachedFromWindow();
    }

    private float ease(float x) {
        x=Math.max(0f,Math.min(1f,x));
        return 1f-(1f-x)*(1f-x)*(1f-x);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(Color.WHITE);
        if (logo==null || wordmark==null) return;
        float w=getWidth(), h=getHeight();
        float titleW=Math.min(w*.86f,h*.78f);
        float logoW=titleW*.72f;
        float titleH=titleW*wordmark.getHeight()/wordmark.getWidth();
        float logoH=logoW*logo.getHeight()/logo.getWidth();
        float gap=-logoW*.035f;
        float top=(h-logoH-titleH-gap)/2f;
        float logoP=ease(progress/.60f);
        float titleP=ease((progress-.18f)/.62f);
        float lift=18f*getResources().getDisplayMetrics().density;
        drawPart(canvas,logo,w/2f,top+logoH/2f+(1f-logoP)*lift,
                logoW*(.88f+.12f*logoP),logoH*(.88f+.12f*logoP),logoP);
        drawPart(canvas,wordmark,w/2f,top+logoH+gap+titleH/2f+(1f-titleP)*lift*.5f,
                titleW,titleH,titleP);
    }

    private void drawPart(Canvas c, Bitmap bitmap, float cx, float cy,
                          float w, float h, float alpha) {
        paint.setAlpha(Math.round(255f*alpha));
        c.drawBitmap(bitmap,null,new RectF(cx-w/2f,cy-h/2f,cx+w/2f,cy+h/2f),paint);
        paint.setAlpha(255);
    }
}
