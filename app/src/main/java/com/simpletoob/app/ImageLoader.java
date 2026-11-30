package com.simpletoob.app;

import android.graphics.*;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Drawable;
import android.os.*;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import org.json.*;

// -----------------------------------------------------------------------------
// ImageLoader
// -----------------------------------------------------------------------------
public final class ImageLoader {
    private final java.util.Map<String,java.util.List<java.lang.ref.WeakReference<ImageView>>> pending=new java.util.HashMap<>();
    private final ExecutorService executor;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final LruCache<String,Bitmap> cache=new LruCache<String,Bitmap>(12*1024*1024) {
        @Override protected int sizeOf(String key,Bitmap value) { return value.getByteCount(); }
    };
    ImageLoader(ExecutorService executor) { this.executor=executor; }
    public void load(String url,ImageView target) {load(url,target,false);}
    public void load(String url,ImageView target,boolean fallback) {
        target.setTag(url); if(!fallback)target.setImageDrawable(null);
        Bitmap hit=cache.get(url); if(hit!=null) { target.setImageBitmap(hit); return; }
        if(!AccountCollections.imageUrl(url))return;
        synchronized(pending){java.util.List<java.lang.ref.WeakReference<ImageView>> rows=pending.get(url);if(rows!=null){rows.add(new java.lang.ref.WeakReference<>(target));return;}rows=new java.util.ArrayList<>();rows.add(new java.lang.ref.WeakReference<>(target));pending.put(url,rows);}
        try { executor.execute(() -> {
            boolean needed=false;synchronized(pending){java.util.List<java.lang.ref.WeakReference<ImageView>> rows=pending.get(url);if(rows!=null)for(java.lang.ref.WeakReference<ImageView> ref:rows){ImageView view=ref.get();if(view!=null&&url.equals(view.getTag())){needed=true;break;}}}
            Bitmap result=needed?fetch(url):null;if(result!=null)cache.put(url,result);
            main.post(()->{java.util.List<java.lang.ref.WeakReference<ImageView>> rows;synchronized(pending){rows=pending.remove(url);}if(result!=null&&rows!=null)for(java.lang.ref.WeakReference<ImageView> ref:rows){ImageView view=ref.get();if(view!=null&&url.equals(view.getTag()))view.setImageBitmap(result);}});
        }); } catch(RejectedExecutionException ignored) { synchronized(pending){pending.remove(url);} }
    }

    private Bitmap fetch(String source) {
        HttpURLConnection c=null;
        try {
            URI uri=URI.create(source); String host=uri.getHost();
            if(!AccountCollections.imageUrl(source))return null;
            c=(HttpURLConnection)new URL(source).openConnection(); c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(6000); c.setReadTimeout(8000); if(c.getResponseCode()!=200) return null;
            byte[] bytes;
            try(InputStream in=c.getInputStream(); ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] b=new byte[4096]; int n;
                while((n=in.read(b))!=-1) { if(out.size()+n>2*1024*1024) return null; out.write(b,0,n); }
                bytes=out.toByteArray();
            }
            BitmapFactory.Options bounds=new BitmapFactory.Options(); bounds.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
            if(bounds.outWidth<=0 || bounds.outHeight<=0) return null;
            BitmapFactory.Options options=new BitmapFactory.Options(); options.inSampleSize=1;
            while(bounds.outWidth/options.inSampleSize>640 || bounds.outHeight/options.inSampleSize>640) options.inSampleSize*=2;
            return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        } catch(Exception ignored) { return null; } finally { if(c!=null) c.disconnect(); }
    }
}

// -----------------------------------------------------------------------------
// Avatars
// -----------------------------------------------------------------------------
/** Public channel art cache. Only subscription/player rows request missing channel metadata. */
final class Avatars {
    private final SimpleToobApp app;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=WorkPools.create("simpletoob-channel-art",1,32,()->android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND));
    private final Map<String,String> known=new ConcurrentHashMap<>();
    private final Set<String> pending=ConcurrentHashMap.newKeySet();
    private final Map<String,List<WeakReference<ImageView>>> waiting=new HashMap<>();
    private final LinkedHashMap<String,JSONObject> saved=new LinkedHashMap<>();
    Avatars(SimpleToobApp app){this.app=app;worker.execute(()->{try{JSONObject data=new JSONObject(app.prefs.text("channel_art_v1","{}"));Iterator<String> keys=data.keys();while(keys.hasNext()){String k=keys.next();JSONObject v=data.optJSONObject(k);if(v!=null&&System.currentTimeMillis()-v.optLong("time")<7L*86400000&&AccountCollections.imageUrl(v.optString("url"))){saved.put(k,v);known.put(k,v.optString("url"));}}}catch(Exception ignored){}});}
    static ImageView view(android.content.Context context,Ui ui){ImageView v=new AvatarView(context,ui.square);v.setScaleType(ImageView.ScaleType.CENTER_CROP);ui.artwork(v,ui.square?0:100);v.setContentDescription(I18n.text(context,"Channel avatar"));return v;}
    void image(String url,ImageView target,int tint){target.setTag(null);target.setImageDrawable(new AppIcons("account",tint,new ThemeStyle(app.prefs,(target.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES)));if(AccountCollections.imageUrl(url))app.thumbnails.load(url,target,true);}
    void bind(String channel,String supplied,ImageView target,int tint,boolean resolve){
        String key=ChannelUrls.parse(channel);if(key==null)key="";String url=AccountCollections.imageUrl(supplied)?supplied:known.getOrDefault(key,"");image(url,target,tint);
        if(!url.isEmpty()){if(!key.isEmpty()&&!url.equals(known.put(key,url)))saveLater(key,url);return;}
        if(!resolve||key.isEmpty())return;target.setTag("channel:"+key);
        synchronized(waiting){waiting.computeIfAbsent(key,k->new ArrayList<>()).add(new WeakReference<>(target));}
        final String channelKey=key;if(!pending.add(key))return;
        try{worker.execute(()->{String result="";try{boolean needed=false;synchronized(waiting){List<WeakReference<ImageView>> rows=waiting.get(channelKey);if(rows!=null)for(WeakReference<ImageView> ref:rows){ImageView view=ref.get();if(view!=null&&("channel:"+channelKey).equals(view.getTag())){needed=true;break;}}}result=known.getOrDefault(channelKey,"");if(result.isEmpty()&&needed&&!app.videoActive&&!app.audioActive)result=app.youtube.channelAvatar(channelKey);if(AccountCollections.imageUrl(result)){known.put(channelKey,result);save(channelKey,result);}}catch(Exception ignored){}final String art=result;main.post(()->{pending.remove(channelKey);List<WeakReference<ImageView>> rows;synchronized(waiting){rows=waiting.remove(channelKey);}if(rows!=null)for(WeakReference<ImageView> ref:rows){ImageView view=ref.get();if(view!=null&&("channel:"+channelKey).equals(view.getTag()))image(art,view,tint);}});});}catch(RejectedExecutionException e){pending.remove(key);synchronized(waiting){waiting.remove(key);}}
    }
    private void saveLater(String key,String url){try{worker.execute(()->save(key,url));}catch(RejectedExecutionException ignored){}}
    private void save(String key,String url){try{JSONObject entry=new JSONObject().put("url",url).put("time",System.currentTimeMillis());saved.remove(key);saved.put(key,entry);while(saved.size()>256)saved.remove(saved.keySet().iterator().next());app.prefs.put("channel_art_v1",new JSONObject(saved).toString());}catch(Exception ignored){}}
}

/** Clip the actual bitmap and gloss together, independently of the theme's background drawable. */
final class AvatarView extends ImageView {
    private final boolean square;
    private final Path shape=new Path();
    AvatarView(android.content.Context context,boolean square){super(context);this.square=square;setOutlineProvider(new android.view.ViewOutlineProvider(){@Override public void getOutline(android.view.View view,Outline outline){float radius=square?0:Math.min(view.getWidth(),view.getHeight())/2f;outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),radius);outline.setAlpha(1);}});setClipToOutline(true);}
    @Override protected void onSizeChanged(int width,int height,int oldWidth,int oldHeight){super.onSizeChanged(width,height,oldWidth,oldHeight);shape.reset();float radius=square?0:Math.min(width,height)/2f;shape.addRoundRect(0,0,width,height,radius,radius,Path.Direction.CW);invalidateOutline();}
    @Override public void draw(Canvas canvas){if(square){super.draw(canvas);return;}int save=canvas.save();canvas.clipPath(shape);super.draw(canvas);canvas.restoreToCount(save);}
}

// -----------------------------------------------------------------------------
// AppIcons
// -----------------------------------------------------------------------------
/** Small density-independent outline icons, drawn locally without an icon font. */
final class AppIcons extends Drawable {
    private static final java.util.LinkedHashMap<String,Path> PATHS=new java.util.LinkedHashMap<>();
    private final String key;private final int color,tile,size;private final boolean bare;private final ThemeStyle theme;private final Path glyph,tileClip=new Path();private final RectF outer=new RectF(1.4f,1.4f,22.6f,22.6f),inner=new RectF(2.4f,2.4f,21.6f,21.6f);private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final Shader tileFill,shine,burnerFill;private int alpha=255;private ColorFilter filter;private boolean enabled=true;
    AppIcons(String key,int color){this(key,color,null);}
    AppIcons(String key,int color,ThemeStyle theme){this(key,color,theme,24);}
    AppIcons(String key,int color,ThemeStyle theme,int size){this(key,color,theme,size,false);}
    AppIcons(String key,int color,ThemeStyle theme,int size,boolean bare){this.bare=bare;this.size=size;this.key=key==null?"action":key;this.color=color;this.theme=theme;boolean classic=theme!=null&&theme.classicIcons;boolean burner=theme!=null&&theme.afterburnerIcons;String cache=(burner?"afterburner:":classic?"classic:":"flat:")+this.key;synchronized(PATHS){Path found=PATHS.get(cache);if(found==null){found=androidx.core.graphics.PathParser.createPathFromPathData(burner?AfterburnerArt.path(this.key):IconArt.path(this.key,classic));found.setFillType(Path.FillType.EVEN_ODD);if(PATHS.size()>=192)PATHS.remove(PATHS.keySet().iterator().next());PATHS.put(cache,found);}glyph=found;}
        int glowInk=burner?theme.burnerInk(this.key,color):color;burnerFill=burner?new LinearGradient(0,3,0,21,ThemePolicy.blend(glowInk,Color.WHITE,.15f),glowInk,Shader.TileMode.CLAMP):null;
        tile=classic?theme.tile(this.key):color;tileFill=classic&&!bare?new LinearGradient(0,1,0,23,ThemePolicy.blend(tile,Color.WHITE,.28f),ThemePolicy.blend(tile,Color.BLACK,.25f),Shader.TileMode.CLAMP):null;shine=classic&&!bare?new LinearGradient(0,2,0,13,ThemePolicy.alpha(Color.WHITE,Math.round(theme.gloss*1.4f)),Color.TRANSPARENT,Shader.TileMode.CLAMP):null;if(classic&&!bare)tileClip.addRoundRect(outer,4.4f,4.4f,Path.Direction.CW);
    }
    @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
    @Override public boolean isAutoMirrored(){return IconArt.directional(key);}
    @Override public boolean isStateful(){return true;}@Override protected boolean onStateChange(int[] state){boolean e=false;for(int v:state)e|=v==android.R.attr.state_enabled;if(e==enabled)return false;enabled=e;invalidateSelf();return true;}
    @Override public void draw(Canvas canvas){Rect bounds=getBounds();if(bounds.width()<=0||bounds.height()<=0)return;int saved=canvas.save(),opacity=enabled?alpha:Math.round(alpha*.4f);canvas.translate(bounds.left,bounds.top);canvas.scale(bounds.width()/24f,bounds.height()/24f);boolean classic=theme!=null&&theme.classicIcons;
        p.setColorFilter(filter);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeWidth(classic?1.9f:1.75f);p.setShader(null);int ink=theme==null?color:theme.ink(color);
        if(classic&&!bare){p.setStyle(Paint.Style.FILL);p.setColor(tile);p.setAlpha(opacity);p.setShader(tileFill);canvas.drawRoundRect(outer,4.4f,4.4f,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.8f);p.setColor(ThemePolicy.blend(tile,Color.BLACK,.5f));p.setAlpha(opacity);canvas.drawRoundRect(outer,4.4f,4.4f,p);p.setColor(Color.WHITE);p.setAlpha(Math.round(opacity*.38f));canvas.drawRoundRect(inner,3.5f,3.5f,p);
            int clipped=canvas.save();canvas.clipPath(tileClip);p.setStyle(Paint.Style.FILL);p.setColor(Color.WHITE);p.setAlpha(opacity);p.setShader(shine);canvas.drawRect(outer.left,outer.top,outer.right,12,p);p.setShader(null);canvas.restoreToCount(clipped);ink=ThemePolicy.luminance(tile)>.3?Color.BLACK:Color.WHITE;canvas.translate(4.4f,4.4f);canvas.scale(.633f,.633f);p.setStrokeWidth(1.9f);
        }
        if(isAutoMirrored()&&getLayoutDirection()==android.view.View.LAYOUT_DIRECTION_RTL)canvas.scale(-1,1,12,12);if(key.equals("dislike"))canvas.rotate(180,12,12);
        if(theme!=null&&theme.afterburnerIcons){
            ink=theme.burnerInk(key,color);p.setColor(ink);p.setStrokeCap(Paint.Cap.SQUARE);p.setStrokeJoin(Paint.Join.MITER);p.setStyle(Paint.Style.STROKE);
            if(theme.glow>0){p.setStrokeWidth(4.6f);p.setAlpha(Math.round(opacity*.07f*theme.glow/100f));canvas.drawPath(glyph,p);p.setStrokeWidth(3.0f);p.setAlpha(Math.round(opacity*.18f*theme.glow/100f));canvas.drawPath(glyph,p);}
            p.setStrokeWidth(1.5f);p.setStyle(IconArt.filled(key,false)?Paint.Style.FILL:Paint.Style.STROKE);p.setShader(burnerFill);p.setColor(ink);p.setAlpha(opacity);canvas.drawPath(glyph,p);p.setShader(null);canvas.restoreToCount(saved);return;
        }
        p.setStyle(IconArt.filled(key,classic)?Paint.Style.FILL:Paint.Style.STROKE);
        if(classic){canvas.save();canvas.translate(0,.7f);p.setColor(Color.BLACK);p.setAlpha(Math.round(opacity*.35f));canvas.drawPath(glyph,p);canvas.restore();}p.setColor(ink);p.setAlpha(opacity);canvas.drawPath(glyph,p);canvas.restoreToCount(saved);
    }
    @Override public void setAlpha(int a){alpha=ThemePolicy.clamp(a,0,255);invalidateSelf();}@Override public int getAlpha(){return alpha;}@Override public void setColorFilter(ColorFilter f){filter=f;invalidateSelf();}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
