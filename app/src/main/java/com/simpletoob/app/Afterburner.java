package com.simpletoob.app;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.*;

/** Original aviation/HUD artwork; ordinary actions keep recognizable silhouettes. */
final class AfterburnerArt {
    private static final Map<String,String> PATHS=new LinkedHashMap<>();
    static {
        put("home","M12 2L14 9L22 16V18L14 15.5V20L17 22H7L10 20V15.5L2 18V16L10 9ZM12 7V16");
        put("search","M17 10L15 5L10 3L5 5L3 10L5 15L10 17L15 15ZM16 16L22 22M10 1V5M1 10H5M10 15V19M15 10H19");
        put("subs|subscriptions","M5 2H19M3 5H21M2 9H22V21H2ZM10 12L16 15L10 18Z");
        put("library|folder","M2 6H9L12 9H22V21H2ZM2 6V3H9L12 6H20M5 18H10");
        put("music|audio","M9 17V5L21 2V16M9 9L21 6M9 17L6 16L3 18V21H6L9 19ZM21 16L18 15L15 17V20H18L21 18Z");
        put("settings","M8 2H16L17 6L21 8L23 12L21 16L17 18L16 22H8L7 18L3 16L1 12L3 8L7 6ZM12 7L17 10V14L12 17L7 14V10Z");
        put("account|profile","M8 3H16L19 7L17 12L12 15L7 12L5 7ZM7 7H17M9 10H15M3 22V18L8 15M21 22V18L16 15M3 22H21");
        put("play","M5 3L22 12L5 21L8 12Z");
        put("pause","M5 3H10V21H5ZM14 3H19V21H14Z");
        put("previous|prev","M4 3V21M20 4L6 12L20 20L17 12Z");
        put("next","M20 3V21M4 4L18 12L4 20L7 12Z");
        put("queue","M2 3H21M2 8H18M2 13H12M2 18H9M15 12L23 17L15 22L17 17Z");
        put("queue-add","M2 3H21M2 8H18M2 13H10M2 18H9M18 12V23M12 17.5H24");
        put("bell|notifications","M5 17L7 13V7L10 3H14L17 7V13L19 17ZM10 20H14M12 1V3");
        put("comment","M2 3H22V17H9L3 22V17H2ZM6 7H18M6 11H15");
        put("download","M9 2H15V11H20L12 19L4 11H9ZM2 18V22H22V18");
        put("save|saved","M4 2H20V22L12 17L4 22ZM8 6H16");
        put("shuffle","M2 5H6L18 19H22M18 15L22 19L18 23M2 19H6L10 14M14 10L18 5H22M18 1L22 5L18 9");
        put("repeat","M3 9V5H21L17 1M21 5L17 9M21 15V19H3L7 23M3 19L7 15");
        put("afterburner","M12 1L15 8L18 6L20 13L17 20L12 23L7 20L4 13L6 7L9 11ZM12 10L15 16L12 21L9 16Z");
        put("theme|moon","M17 2L11 5L8 11L10 17L16 20L22 17L18 22H10L4 18L2 12L5 5L11 2Z");
        put("border","M6 4H18L22 8V16L18 20H6L2 16V8ZM8 12H16");
        put("gloss","M6 3H18L22 7V17L18 21H6L2 17V7ZM4 11H20M16 5V10M13 7H19");
        put("network","M2 7L7 3H17L22 7M5 12L9 8H15L19 12M8 16L11 13H13L16 16M11 20H13");
    }
    private static void put(String keys,String path){for(String key:keys.split("\\|"))PATHS.put(key,path);}
    static String path(String key){String own=PATHS.get(key);if(own!=null)return own;String line=IconArt.path(key,false);return IconArt.directional(key)||IconArt.filled(key,false)?line:line+"M2 4V2H4M20 22H22V20";}
    static int color(String key,int accent,int hot,int ice){if(Arrays.asList("afterburner","music","audio","playlist","network","volume").contains(key))return ice;if(Arrays.asList("bell","notifications","download","save","saved","like","sun").contains(key))return hot;return accent;}
}

/** One small repeating weave per Ui instance. No screen-sized textures or animation loops. */
final class CarbonWeave {
    private static final LinkedHashMap<Integer,Shader> CACHE=new LinkedHashMap<>();
    static synchronized Shader create(float density){
        int cell=Math.max(3,Math.round(4*density)),size=cell*4;Shader known=CACHE.get(cell);if(known!=null)return known;
        Bitmap tile=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(tile);Paint paint=new Paint();
        for(int row=0;row<4;row++)for(int col=0;col<4;col++){
            int x=col*cell,y=row*cell;boolean vertical=((col-row+4)&3)<2;
            paint.setShader(new LinearGradient(x,y,vertical?x+cell:x,vertical?y:y+cell,new int[]{0x30000000,0x265f7389,0x0a000000,0x38000000},new float[]{0,.25f,.65f,1},Shader.TileMode.CLAMP));canvas.drawRect(x,y,x+cell,y+cell,paint);
            paint.setShader(null);paint.setColor(0x175e7488);paint.setStrokeWidth(Math.max(1,density*.35f));
            if(vertical)canvas.drawLine(x+cell*.55f,y,x+cell*.55f,y+cell,paint);else canvas.drawLine(x,y+cell*.55f,x+cell,y+cell*.55f,paint);
        }
        Shader shader=new BitmapShader(tile,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);if(CACHE.size()>=8)CACHE.remove(CACHE.keySet().iterator().next());CACHE.put(cell,shader);return shader;
    }
}

/** Carbon instrument panels, thermal edge lights and a blue exhaust motif. */
final class AfterburnerSurface extends Drawable {
    static final int PANEL=0,BACKGROUND=1,FRAME=2,CHROME=3;
    private final ThemeStyle theme;private final int source,border,mode;private final float radius;private final boolean inset;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final RectF box=new RectF(),inner=new RectF();private final Path clip=new Path(),flame=new Path();private Shader face,edge,exhaust;private boolean enabled=true,pressed,focused;private int alpha=255;private ColorFilter filter;
    AfterburnerSurface(ThemeStyle theme,int source,int border,float radius,boolean inset,int mode){this.theme=theme;this.source=source;this.border=border;this.radius=radius;this.inset=inset;this.mode=mode;}
    @Override protected void onBoundsChange(Rect b){
        float unit=theme.density,pad=mode==BACKGROUND?0:unit;box.set(b.left+pad,b.top+pad,b.right-pad,b.bottom-pad);inner.set(box);inner.inset(unit*2,unit*2);clip.reset();clip.addRoundRect(box,radius,radius,Path.Direction.CW);
        int top=ThemePolicy.blend(source,theme.dark?0xff61778b:Color.WHITE,inset?.025f:.07f),bottom=ThemePolicy.blend(source,Color.BLACK,theme.dark?.20f:.045f);
        if(mode==BACKGROUND&&source==Color.BLACK){top=source;bottom=source;}
        face=new LinearGradient(box.left,box.top,box.right,Math.max(box.top+1,box.bottom),new int[]{top,source,bottom},new float[]{0,.46f,1},Shader.TileMode.CLAMP);
        edge=new LinearGradient(box.left,box.top,Math.max(box.left+1,box.right),box.top,new int[]{theme.accent,theme.hot,theme.accent},new float[]{0,.65f,1},Shader.TileMode.CLAMP);
        float height=Math.min(box.height()*.38f,220*unit),width=Math.min(box.width()*.32f,130*unit),x=box.right-width*.9f,y=box.bottom-height*.1f;
        flame.reset();flame.moveTo(x,y-height);flame.cubicTo(x+width*.16f,y-height*.70f,x+width*.12f,y-height*.48f,x+width*.30f,y-height*.35f);flame.lineTo(x+width*.43f,y-height*.58f);flame.cubicTo(x+width*.85f,y-height*.16f,x+width*.28f,y,x,y);flame.cubicTo(x-width*.58f,y-height*.06f,x-width*.58f,y-height*.43f,x-width*.30f,y-height*.67f);flame.lineTo(x-width*.17f,y-height*.39f);flame.cubicTo(x+width*.02f,y-height*.51f,x-width*.12f,y-height*.78f,x,y-height);flame.close();
        exhaust=new LinearGradient(0,y-height,0,Math.max(y-height+1,y),ThemePolicy.alpha(theme.ice,0),ThemePolicy.alpha(theme.ice,theme.dark?48:34),Shader.TileMode.CLAMP);
    }
    private void color(int value,int opacity){paint.setColor(value);paint.setAlpha(Color.alpha(value)*opacity/255);}
    @Override public void draw(Canvas canvas){
        if(box.width()<=0||box.height()<=0)return;int opacity=enabled?alpha:Math.round(alpha*.4f),fill=Color.alpha(source)*opacity/255;float unit=theme.density;
        paint.setColorFilter(filter);paint.setShader(null);paint.setStyle(Paint.Style.FILL);
        if(mode!=FRAME&&fill>0){
            color(Color.WHITE,fill);paint.setShader(face);canvas.drawRoundRect(box,radius,radius,paint);paint.setShader(null);
            int saved=canvas.save();canvas.clipPath(clip);paint.setShader(theme.carbon);paint.setAlpha(Math.round(fill*theme.texture/100f*(mode==BACKGROUND?1:.65f)));canvas.drawRect(box,paint);paint.setShader(null);
            if(mode==BACKGROUND){color(Color.WHITE,opacity);paint.setShader(exhaust);canvas.drawPath(flame,paint);paint.setShader(null);}canvas.restoreToCount(saved);
        }
        if(mode==BACKGROUND)return;
        if(pressed){paint.setStyle(Paint.Style.FILL);color(ThemePolicy.alpha(theme.ice,28),opacity);canvas.drawRoundRect(box,radius,radius,paint);}
        if(mode==PANEL&&Color.alpha(border)==0&&!pressed&&!focused)return;
        boolean active=focused||pressed;int edgeAlpha=mode==FRAME?125:mode==CHROME?150:active?255:155;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(unit*(active?1.5f:1));paint.setShader(edge);color(Color.WHITE,Math.round(opacity*edgeAlpha/255f));
        if(theme.glow>0){paint.setStrokeWidth(unit*4);paint.setAlpha(Math.round(opacity*.08f*theme.glow/100f));canvas.drawRoundRect(box,radius,radius,paint);paint.setStrokeWidth(unit*2.5f);paint.setAlpha(Math.round(opacity*.16f*theme.glow/100f));canvas.drawRoundRect(box,radius,radius,paint);}
        paint.setStrokeWidth(unit*(active?1.5f:1));paint.setAlpha(Math.round(opacity*edgeAlpha/255f));canvas.drawRoundRect(box,radius,radius,paint);paint.setShader(null);
        if(inner.width()>0&&inner.height()>0){color(ThemePolicy.alpha(theme.ice,theme.dark?54:75),opacity);paint.setStrokeWidth(.65f*unit);canvas.drawRoundRect(inner,Math.max(0,radius-unit*2),Math.max(0,radius-unit*2),paint);}
        if(mode==CHROME||mode==PANEL&&box.width()>120*unit){paint.setStyle(Paint.Style.FILL);color(theme.hot,opacity);float width=Math.min(28*unit,box.width()*.12f);canvas.drawRect(box.left+Math.max(radius,8*unit),box.bottom-2*unit,box.left+Math.max(radius,8*unit)+width,box.bottom,paint);}
        paint.setStyle(Paint.Style.FILL);paint.setShader(null);
    }
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] state){boolean e=false,p=false,f=false;for(int s:state){e|=s==android.R.attr.state_enabled;p|=s==android.R.attr.state_pressed;f|=s==android.R.attr.state_focused||s==android.R.attr.state_selected||s==android.R.attr.state_activated;}boolean changed=e!=enabled||p!=pressed||f!=focused;enabled=e;pressed=p;focused=f;if(changed)invalidateSelf();return changed;}
    @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);outline.setAlpha(1);}
    @Override public void setAlpha(int value){alpha=ThemePolicy.clamp(value,0,255);invalidateSelf();}@Override public int getAlpha(){return alpha;}@Override public void setColorFilter(ColorFilter value){filter=value;invalidateSelf();}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
