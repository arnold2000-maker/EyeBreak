package ru.eyebreak.app;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.View;

final class Glass extends Drawable {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius;private final boolean solid;private final boolean dark;
    Glass(float radius,boolean solid,boolean dark){this.radius=radius;this.solid=solid;this.dark=dark;}
    public void draw(Canvas c){Rect b=getBounds();RectF r=new RectF(b.left+1,b.top+1,b.right-1,b.bottom-1);p.setStyle(Paint.Style.FILL);
        if(dark)p.setColor(Color.rgb(28,26,25));
        else if(solid)p.setColor(Color.argb(247,255,253,250));
        else{p.setShader(new LinearGradient(0,b.top,b.right,b.bottom,new int[]{0x65FFFFFF,0x36FFFFFF},null,Shader.TileMode.CLAMP));}
        c.drawRoundRect(r,radius,radius,p);p.setShader(null);p.setColor(dark?0x33333333:0xA0FFFFFF);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);c.drawRoundRect(r,radius,radius,p);p.setStyle(Paint.Style.FILL);
    }
    public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    static final class Backdrop extends View {
        private static Bitmap bitmap;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);private final RectF destination=new RectF();
        Backdrop(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);if(bitmap==null){try(java.io.InputStream in=c.getAssets().open("background.png")){bitmap=BitmapFactory.decodeStream(in);}catch(Exception ignored){}} }
        protected void onSizeChanged(int width,int height,int oldw,int oldh){if(bitmap!=null){float scale=Math.max(width/(float)bitmap.getWidth(),height/(float)bitmap.getHeight());float w=bitmap.getWidth()*scale,h=bitmap.getHeight()*scale;destination.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2);}}
        protected void onDraw(Canvas canvas){super.onDraw(canvas);if(bitmap!=null)canvas.drawBitmap(bitmap,null,destination,paint);else canvas.drawColor(0xFFB6B2AD);}
    }
}
