package com.simpletoob.app;

import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.View;
import java.util.*;

/** Pack choices and color arithmetic are shared by every app-owned control. */
final class ThemePolicy {
    static final String FLAT="Flat minimal",CLASSIC="Classic gloss",AFTERBURNER="Afterburner Tribute",FOLLOW="Follow theme";
    static final int BURNER_RED=0xffff4035,BURNER_ORANGE=0xffff943d,BURNER_ICE=0xff79dcff;
    static String pack(String value){return CLASSIC.equals(value)?CLASSIC:AFTERBURNER.equals(value)?AFTERBURNER:FLAT;}
    static String icons(String theme,String icons){return FOLLOW.equals(icons)?pack(theme):pack(icons);}
    static boolean classic(String theme,String icons){return CLASSIC.equals(icons(theme,icons));}
    static boolean afterburner(String theme,String icons){return AFTERBURNER.equals(icons(theme,icons));}
    static String accentKey(String pack){return AFTERBURNER.equals(pack(pack))?"afterburner_accent":"accent";}
    static boolean dark(String mode,boolean systemDark){return "Dark".equals(mode)||"System".equals(mode)&&systemDark;}
    static boolean outlined(String theme,String buttons){return "Outlined".equals(buttons)||FOLLOW.equals(buttons)&&!CLASSIC.equals(pack(theme));}
    static int clamp(int n,int min,int max){return Math.max(min,Math.min(max,n));}
    static int blend(int a,int b,float amount){float t=Math.max(0,Math.min(1,amount));return 0xff000000|(Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t)<<16)|(Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t)<<8)|Math.round((a&255)*(1-t)+(b&255)*t);}
    static int alpha(int color,int alpha){return (color&0xffffff)|(clamp(alpha,0,255)<<24);}
    static double luminance(int color){double out=0;double[] weights={.2126,.7152,.0722};for(int i=0;i<3;i++){double c=((color>>(16-i*8))&255)/255d;out+=weights[i]*(c<=.04045?c/12.92:Math.pow((c+.055)/1.055,2.4));}return out;}
    static double contrast(int a,int b){double x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    static int readable(int ink,int background,double minimum){if(contrast(ink,background)>=minimum)return ink;int target=foreground(background);for(int n=1;n<=16;n++){int adjusted=blend(ink,target,n/16f);if(contrast(adjusted,background)>=minimum)return adjusted;}return target;}
    static int foreground(int color){return luminance(color)>.179?0xff000000:0xffffffff;}
    static int surfaceFill(int color,int surface,boolean classic,boolean outlined){return classic&&outlined?alpha(blend(surface,color,.10f),(color>>>24)&255):color;}
    static int controlFace(int color,int surface,boolean classic,boolean outlined){return outlined&&!classic?surface:surfaceFill(color,surface,classic,outlined);}
    static boolean paintSurface(boolean classic,boolean outlined,int alpha){return alpha>0&&(classic||!outlined);}
    static int chrome(int surface,int accent,boolean dark){return blend(surface,accent,dark?.24f:.16f);}
    static String signature(Prefs p){return p.text("theme_pack",FLAT)+"|"+p.text("icon_pack",FOLLOW)+"|"+p.text("button_style",FOLLOW)+"|"+p.text("icon_color_mode","Pack colors")+"|"+p.number("icon_color",0xff80c8ff)+"|"+p.number("gloss_strength",65)+"|"+p.number("afterburner_glow",65)+"|"+p.number("carbon_strength",45)+"|"+p.number("afterburner_accent",BURNER_RED)+"|"+p.text("theme","System")+"|"+p.number("accent",0xffff7666)+"|"+p.number("gray",16)+"|"+p.text("tone","Neutral")+"|"+p.flag("square_buttons",false)+"|"+p.number("button_radius",16)+"|"+p.number("font_scale",100)+"|"+p.text("font_family","sans-serif")+"|"+p.number("panel_padding",20)+"|"+VideoLayoutPolicy.signature(p);}
}

final class ThemeStyle {
    final boolean classic,classicIcons,afterburner,afterburnerIcons,decorated,outlined,dark;final int bg,surface,text,muted,accent,onAccent,line,gloss,glow,texture,hot,ice,customIcon,chrome,chromeText;final String iconColor;final float density;final Shader carbon;
    ThemeStyle(Prefs p,boolean dark){this(p,dark,1);}
    ThemeStyle(Prefs p,boolean dark,float density){
        dark=ThemePolicy.dark(p.text("theme","System"),dark);
        this.density=Math.max(.5f,Math.min(5,density));this.dark=dark;String pack=ThemePolicy.pack(p.text("theme_pack",ThemePolicy.FLAT));classic=ThemePolicy.CLASSIC.equals(pack);afterburner=ThemePolicy.AFTERBURNER.equals(pack);decorated=classic||afterburner;classicIcons=ThemePolicy.classic(pack,p.text("icon_pack",ThemePolicy.FOLLOW));afterburnerIcons=ThemePolicy.afterburner(pack,p.text("icon_pack",ThemePolicy.FOLLOW));outlined=ThemePolicy.outlined(pack,p.text("button_style",ThemePolicy.FOLLOW));
        int gray=ThemePolicy.clamp(p.number("gray",16),0,48),r=gray,g=gray,b=gray;if(gray>0&&p.text("tone","Neutral").equals("Cool"))b+=8;if(gray>0&&p.text("tone","Neutral").equals("Warm"))r+=8;
        int base=dark?Color.rgb(r,g,b):Color.rgb(248,248,250);bg=afterburner?(dark&&gray==0?Color.BLACK:ThemePolicy.blend(base,dark?0xff080f18:0xffc2cbd4,dark?.18f:.20f)):base;surface=afterburner?(dark?ThemePolicy.blend(Color.rgb(r+12,g+12,b+12),0xff152331,.26f):0xffeff2f5):dark?Color.rgb(r+12,g+12,b+12):Color.WHITE;text=afterburner?(dark?0xffedf5fc:0xff151e29):dark?0xfff4f4f7:0xff19191e;muted=afterburner?(dark?0xffb9c8d5:0xff455365):dark?0xffb4b4be:0xff555563;line=afterburner?(dark?0xff3c4a57:0xffa4b1bd):dark?Color.rgb(r+32,g+32,b+32):0xffdddde4;
        accent=0xff000000|p.number(ThemePolicy.accentKey(pack),afterburner?ThemePolicy.BURNER_RED:0xffff7666);onAccent=ThemePolicy.foreground(accent);gloss=ThemePolicy.clamp(p.number("gloss_strength",65),0,100);glow=ThemePolicy.clamp(p.number("afterburner_glow",65),0,100);texture=ThemePolicy.clamp(p.number("carbon_strength",45),0,100);iconColor=p.text("icon_color_mode","Pack colors");customIcon=0xff000000|p.number("icon_color",accent);chrome=afterburner?ThemePolicy.blend(surface,dark?Color.BLACK:0xffa6b3c0,.22f):ThemePolicy.chrome(surface,accent,dark);chromeText=ThemePolicy.readable(text,chrome,4.5);hot=dark?ThemePolicy.BURNER_ORANGE:0xffa8410a;ice=dark?ThemePolicy.BURNER_ICE:0xff006784;carbon=afterburner?CarbonWeave.create(this.density):null;
    }
    int ink(int requested){if(requested==Color.WHITE||requested==Color.BLACK)return requested;if(iconColor.equals("Text"))return text;if(iconColor.equals("Accent"))return ThemePolicy.readable(accent,bg,3);if(iconColor.equals("Custom"))return ThemePolicy.readable(customIcon,bg,3);return ThemePolicy.readable(requested,bg,3);}
    int tile(String key){if(iconColor.equals("Accent"))return accent;if(iconColor.equals("Custom"))return customIcon;if(iconColor.equals("Text"))return ThemePolicy.blend(text,surface,.35f);return IconArt.color(key,accent);}
    int burnerInk(String key,int requested){if(requested==Color.WHITE||requested==Color.BLACK||!iconColor.equals("Pack colors"))return ink(requested);return ThemePolicy.readable(AfterburnerArt.color(key,accent,hot,ice),bg,3.5);}
}

/** Hand-drawn vector glyphs. No font icons, image downloads, or per-icon asset files. */
final class IconArt {
    private static final Map<String,String> LINE=new LinkedHashMap<>(),SOLID=new HashMap<>();
    private static final Set<String> FILLED=new HashSet<>(Arrays.asList("play","pause","more","stop"));
    static {
        put("home","M3 10.5L12 3L21 10.5M5.5 9V21H10V14H14V21H18.5V9","M2 10L12 2L22 10L20 12L19 11V22H13V15H10V22H5V11L4 12Z");
        put("search","M16 16L21 21M17.5 10A7.5 7.5 0 1 1 2.5 10A7.5 7.5 0 1 1 17.5 10Z","M10 2A8 8 0 1 0 15.5 15.8L21 22L23 20L17 14.5A8 8 0 0 0 10 2ZM10 5A5 5 0 1 1 10 15A5 5 0 1 1 10 5Z");
        put("subs|subscriptions","M4 3H20M3 6H21M3 9H21V21H3ZM10 12L16 15L10 18Z","M4 2H20V4H4ZM2 6H22V8H2ZM2 10H22V23H2ZM9 13V20L16 16.5Z");
        put("library|folder","M3 6H10L12 8H21V20H3ZM3 6V4H10L12 6H20","M2 5Q2 3 4 3H10L13 6H21Q23 6 23 8V20Q23 22 21 22H3Q1 22 1 20V7Q1 5 2 5Z");
        put("music|audio","M9 17V5L20 3V15M9 8L20 6M9 17C9 21 3 22 3 19C3 16 9 15 9 17ZM20 15C20 19 14 20 14 17C14 14 20 13 20 15Z","M8 5L21 2V16C21 21 13 23 13 18C13 15 17 14 18 15V8L11 10V19C11 23 3 25 3 20C3 17 7 16 8 17Z");
        put("settings","M9 3H15L16 6L19 7L21 12L19 17L16 18L15 21H9L8 18L5 17L3 12L5 7L8 6ZM16 12A4 4 0 1 1 8 12A4 4 0 1 1 16 12Z","M9 1H15L16 5L20 6L23 11L21 16L17 18L15 23H9L8 19L4 18L1 13L3 8L7 6ZM16 12A4 4 0 1 1 8 12A4 4 0 1 1 16 12Z");
        put("account|profile","M16 7A4 4 0 1 1 8 7A4 4 0 1 1 16 7ZM4 21V18C4 11 20 11 20 18V21Z","M17 6A5 5 0 1 1 7 6A5 5 0 1 1 17 6ZM3 23V19C3 10 21 10 21 19V23Z");
        put("back","M14 4L6 12L14 20M6 12H21",null);
        put("chevron|next-page","M9 5L16 12L9 19",null);
        put("close|cancel","M5 5L19 19M19 5L5 19",null);
        put("more","M12 3A2 2 0 1 0 12 7A2 2 0 1 0 12 3ZM12 10A2 2 0 1 0 12 14A2 2 0 1 0 12 10ZM12 17A2 2 0 1 0 12 21A2 2 0 1 0 12 17Z",null);
        put("play","M7 3L22 12L7 21Z",null);put("pause","M5 3H10V21H5ZM14 3H19V21H14Z",null);put("stop","M5 5H19V19H5Z",null);
        put("previous|prev","M5 4V20M19 4L7 12L19 20Z",null);put("next","M19 4V20M5 4L17 12L5 20Z",null);
        put("rewind","M13 5L3 12L13 19ZM22 5L12 12L22 19Z",null);put("forward","M2 5L12 12L2 19ZM11 5L21 12L11 19Z",null);
        put("fullscreen|expand|full","M3 9V3H9M15 3H21V9M21 15V21H15M9 21H3V15",null);put("exit-fullscreen|collapse","M3 9H9V3M15 3V9H21M21 15H15V21M9 21V15H3",null);
        put("download","M12 3V15M6 10L12 16L18 10M3 17V21H21V17","M9 2H15V11H20L12 19L4 11H9ZM2 19H6V21H18V19H22V24H2Z");
        put("upload","M12 17V3M6 9L12 3L18 9M3 17V21H21V17",null);
        put("playlist","M3 5H16M3 10H16M3 15H10M15 12V20M15 14L21 13V18M15 20C15 23 10 23 10 21C10 18 15 18 15 20ZM21 18C21 21 16 21 16 19C16 16 21 16 21 18Z",null);
        put("queue","M3 4H21M3 9H21M3 14H12M3 19H10M16 13L23 17.5L16 22Z",null);
        put("queue-add","M3 4H21M3 9H21M3 14H11M3 19H11M18 13V23M13 18H23",null);
        put("gaming","M7 7H17Q20 7 21 11L23 18Q23 22 19 20L15 16H9L5 20Q1 22 1 18L3 11Q4 7 7 7ZM7 9V15M4 12H10M16 11H16.1M19 14H19.1",null);
        put("film","M3 3H21V21H3ZM7 3V21M17 3V21M3 8H7M3 16H7M17 8H21M17 16H21M10 8L15 12L10 16Z",null);
        put("history|clock","M3 10A9 9 0 1 1 4 17M3 4V10H9M12 6V12L16 15",null);
        put("save|saved","M5 3H19V22L12 17L5 22Z","M4 2H20V23L12 18L4 23Z");
        put("like","M8 10L12 3H15V10H21V14L18 21H8ZM3 10H6V21H3Z","M8 9L12 1H16V9H23V14L19 23H8ZM1 9H6V23H1Z");
        put("dislike","M8 10L12 3H15V10H21V14L18 21H8ZM3 10H6V21H3Z","M8 9L12 1H16V9H23V14L19 23H8ZM1 9H6V23H1Z");
        put("check|mark-read","M4 12L9 17L21 5",null);put("check-all","M2 12L6 16L17 5M10 16L13 19L23 9",null);
        put("mark-unread","M2 6H16V21H2ZM7 10L12 13.5L7 17ZM23 4A3 3 0 1 1 17 4A3 3 0 1 1 23 4Z",null);
        put("refresh|retry","M20 10A8 8 0 1 0 19 17M16 4L21 8L16 10",null);
        put("bell|notifications","M5 17L7 14V9C7 2 17 2 17 9V14L19 17ZM10 20Q12 23 14 20","M12 1C8 1 5 4 5 9V14L2 19H22L19 14V9C19 4 16 1 12 1ZM9 21C9 25 15 25 15 21Z");
        put("comment","M3 3H21V17H9L3 22ZM7 8H17M7 12H14","M2 2H22V18H9L2 24ZM6 7V9H18V7ZM6 12V14H15V12Z");
        put("link","M9 15L15 9M8 17L6 19A4 4 0 0 1 1 14L6 9A4 4 0 0 1 12 9M12 15A4 4 0 0 0 18 15L23 10A4 4 0 0 0 18 5L16 7",null);
        put("add","M12 3V21M3 12H21",null);put("remove","M3 12H21",null);
        put("trash|delete","M3 6H21M9 3H15M6 6L7 22H17L18 6M10 10V18M14 10V18","M5 7H19L18 23H6ZM3 3H9V1H15V3H21V6H3Z");
        put("edit","M4 16L16 4L20 8L8 20L3 21ZM14 6L18 10",null);
        put("share","M8 12L17 6M8 12L17 18M8 12A3 3 0 1 1 2 12A3 3 0 1 1 8 12ZM22 5A3 3 0 1 1 16 5A3 3 0 1 1 22 5ZM22 19A3 3 0 1 1 16 19A3 3 0 1 1 22 19Z",null);
        put("shuffle","M3 5H6L18 19H22M18 16L22 19L18 22M3 19H6L10 14M14 10L18 5H22M18 2L22 5L18 8",null);
        put("repeat","M4 9V6H20L16 2M20 6L16 10M20 15V18H4L8 22M4 18L8 14",null);
        put("theme|moon","M18 3A9 9 0 1 0 21 17A10 10 0 0 1 18 3Z","M17 2A10 10 0 1 0 22 17C14 19 10 8 17 2Z");
        put("sun","M16 12A4 4 0 1 1 8 12A4 4 0 1 1 16 12ZM12 1V4M12 20V23M1 12H4M20 12H23M4 4L6 6M18 18L20 20M20 4L18 6M6 18L4 20",null);
        put("palette|color","M12 2C-2 2-1 22 10 22H13C18 22 12 17 16 16H19C26 16 24 2 12 2ZM7 7H7.1M13 5H13.1M19 8H19.1M5 13H5.1",null);
        put("icons|grid","M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z",null);
        put("gloss","M5 3H19Q22 3 22 6V18Q22 21 19 21H5Q2 21 2 18V6Q2 3 5 3ZM4 11Q12 15 20 11M16 5V10M13.5 7.5H18.5",null);
        put("language|globe","M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12ZM3 12H21M12 3C6 8 6 16 12 21C18 16 18 8 12 3ZM5 7H19M5 17H19",null);
        put("font","M3 4H21M12 4V21M8 21H16",null);
        put("contrast","M12 3A9 9 0 1 1 12 21A9 9 0 1 1 12 3ZM12 3V21",null);
        put("layout|list","M3 4H8V9H3ZM11 5H21M11 8H18M3 14H8V19H3ZM11 15H21M11 18H18",null);
        put("sort","M3 5H21M3 10H16M3 15H11M3 20H6M18 12V22M14 18L18 22L22 18",null);
        put("calendar","M3 5H21V22H3ZM7 2V8M17 2V8M3 10H21M7 14H9M14 14H16M7 18H9",null);
        put("visible|visibility","M2 12Q12-1 22 12Q12 25 2 12ZM15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12Z",null);
        put("hidden","M2 12Q12 0 22 12Q12 24 2 12M3 3L21 21",null);
        put("filter","M2 4H22L15 12V19L9 22V12Z",null);
        put("info|help","M21 12A9 9 0 1 1 3 12A9 9 0 1 1 21 12ZM12 10V17M12 6H12.1",null);
        put("login|logout","M10 3H3V21H10M8 12H22M17 7L22 12L17 17",null);
        put("speed","M3 19A10 10 0 1 1 21 19M12 14L18 6M14 14A2 2 0 1 1 10 14A2 2 0 1 1 14 14Z",null);
        put("quality","M3 5H21V18H3ZM7 22H17M12 18V22M6 9V14M10 9V14M6 11.5H10M14 9H16C20 9 20 14 16 14H14Z",null);
        put("captions","M2 5H22V19H2ZM10 9Q5 7 5 12Q5 17 10 15M19 9Q14 7 14 12Q14 17 19 15",null);
        put("chapters","M3 3H21V21H3ZM8 3V21M12 8H18M12 13H18M12 18H16",null);
        put("undo","M8 5L3 10L8 15M3 10H15Q22 10 21 17Q20 22 14 21",null);
        put("network","M2 8Q12 0 22 8M5 12Q12 6 19 12M8 16Q12 12 16 16M12 20H12.1",null);
        put("storage","M4 3H20V21H4ZM7 7H17M7 12H17M7 17H11M17 17H17.1",null);
        put("import","M5 3H19V8M5 16V21H19V16M12 6V17M8 13L12 17L16 13",null);
        put("lock","M5 10H19V22H5ZM8 10V6A4 4 0 0 1 16 6V10M12 15V18",null);
        put("volume","M3 9H7L13 4V20L7 15H3ZM17 8Q21 12 17 16M20 5Q26 12 20 19",null);
        put("mute","M3 9H7L13 4V20L7 15H3ZM17 9L23 15M23 9L17 15",null);
        put("border","M7 5H17Q21 5 21 9V15Q21 19 17 19H7Q3 19 3 15V9Q3 5 7 5ZM8 12H16",null);put("radius","M4 20V11Q4 4 11 4H20M4 16H8M16 4V8",null);
        put("cpu","M6 6H18V18H6ZM9 9H15V15H9ZM9 2V6M15 2V6M9 18V22M15 18V22M2 9H6M2 15H6M18 9H22M18 15H22",null);
        put("copy","M8 7H21V22H8ZM3 17V2H16",null);put("move-up","M12 21V3M5 10L12 3L19 10",null);put("move-down","M12 3V21M5 14L12 21L19 14",null);
        put("power","M12 2V12M6 5A9 9 0 1 0 18 5",null);
        put("afterburner","M12 2L14 9L22 16V18L14 15.5V20L17 22H7L10 20V15.5L2 18V16L10 9ZM12 7V16",null);
        put("action","M4 3H20V21H4ZM9 8L15 12L9 16",null);
    }
    private static void put(String keys,String line,String solid){for(String key:keys.split("\\|")){LINE.put(key,line);if(solid!=null)SOLID.put(key,solid);}}
    static Set<String> keys(){return Collections.unmodifiableSet(LINE.keySet());}
    static String path(String key,boolean classic){String known=LINE.containsKey(key)?key:"action";return classic&&SOLID.containsKey(known)?SOLID.get(known):LINE.get(known);}
    static boolean filled(String key,boolean classic){return FILLED.contains(key)||classic&&SOLID.containsKey(key);}
    static boolean directional(String key){return Arrays.asList("back","chevron","next-page","previous","prev","next","rewind","forward","undo","login","logout").contains(key);}
    static int color(String key,int accent){if(Arrays.asList("bell","notifications","save","saved","sun").contains(key))return 0xffca8e23;if(Arrays.asList("music","audio","playlist","theme","moon").contains(key))return 0xff7950ad;if(Arrays.asList("download","check","check-all","mark-read","import").contains(key))return 0xff368553;if(Arrays.asList("play","pause","stop","trash","delete","dislike","close").contains(key))return 0xffbf424b;if(Arrays.asList("settings","cpu","storage","border","radius","quality").contains(key))return 0xff657488;if(Arrays.asList("palette","color","gloss","icons").contains(key))return 0xffbd623a;return 0xff357fc0;}
    static String label(String value,String fallback){String s=value==null?"":value.toLowerCase(Locale.ROOT).trim();
        if(s.isEmpty()||s.matches("[0-9.%#\\s]+")||s.equals("●"))return "";
        if(s.contains("afterburner")||s.contains("carbon")||s.contains("glow"))return "afterburner";
        if(s.contains("verify")&&s.contains("session"))return "check";if(s.contains("remove saved session"))return "logout";if(s.contains("gaming"))return "gaming";if(s.contains("trailer"))return "film";
        if(s.contains("queue")){if(s.contains("add"))return "queue-add";if(s.contains("clear")||s.contains("remove"))return "trash";return "queue";}
        if(s.contains("mark all"))return "check-all";if(s.contains("unviewed")||s.contains("unread"))return "mark-unread";if(s.contains("mark")&&(s.contains("viewed")||s.contains("read")))return "mark-read";
        if(s.contains("button")||s.contains("border"))return "border";if(s.equals("text"))return "font";if(s.equals("custom"))return "palette";if(s.contains("flat minimal"))return "grid";if(s.contains("classic gloss")||s.contains("gloss"))return "gloss";if(s.contains("icon"))return "icons";if(s.contains("theme")||s.contains("appearance"))return "theme";
        if(s.contains("accent")||s.contains("color"))return "palette";if(s.contains("dark")||s.contains("gray")||s.contains("black"))return "moon";if(s.contains("light"))return "sun";if(s.equals("system"))return "quality";
        if(s.contains("sign out")||s.contains("remove app session")||s.contains("log out"))return "logout";if(s.contains("sign in")||s.contains("sign-in"))return "login";
        if(s.contains("profile")||s.contains("account"))return "account";if(s.contains("channel")||s.contains("subscri"))return "subs";if(s.contains("notif")||s.contains("upload alert"))return "bell";
        if(s.contains("comment")||s.contains("repl"))return "comment";if(s.contains("dislike"))return "dislike";if(s.contains("like")||s.contains("rating"))return "like";
        if(s.contains("playlists")||s.contains("playlist"))return "playlist";if(s.contains("download"))return "download";if(s.contains("import")||s.equals("csv"))return "import";
        if(s.contains("audio track"))return "volume";if(s.contains("audio")||s.contains("listen")||s.contains("music"))return "music";if(s.contains("shuffle"))return "shuffle";if(s.contains("repeat")||s.contains("loop"))return "repeat";
        if(s.startsWith("previous"))return "previous";if(s.startsWith("next"))return "next";if(s.startsWith("rewind"))return "rewind";if(s.startsWith("forward"))return "forward";if(s.contains("pause"))return "pause";if(s.contains("resume")||s.contains("play"))return "play";if(s.contains("stop")||s.contains("clear queue"))return "stop";
        if(s.contains("undo"))return "undo";if(s.contains("chapter"))return "chapters";if(s.contains("speed"))return "speed";if(s.contains("quality")||s.contains("resolution"))return "quality";if(s.startsWith("cc")||s.contains("caption")||s.contains("subtitle"))return "captions";
        if(s.contains("history"))return "history";if(s.contains("save"))return "save";if(s.contains("language")||s.contains("region"))return "language";
        if(s.contains("delete")||s.contains("remove")||s.contains("clear"))return "trash";if(s.contains("rename")||s.contains("edit"))return "edit";if(s.contains("create")||s.contains("add"))return "add";
        if(s.contains("check now")||s.contains("refresh")||s.contains("retry")||s.contains("reload"))return "refresh";if(s.contains("timer")||s.contains("interval"))return "clock";
        if(s.contains("share"))return "share";if(s.contains("copy"))return "copy";if(s.contains("link"))return "link";if(s.contains("move up"))return "move-up";if(s.contains("move down"))return "move-down";
        if(s.contains("sort"))return "sort";if(s.contains("hide")||s.contains("hidden"))return "hidden";if(s.contains("filter"))return "filter";if(s.contains("font")||s.contains("text size"))return "font";if(s.contains("network")||s.contains("connection"))return "network";
        if(s.contains("buffer")||s.contains("codec")||s.contains("decoder")||s.contains("engine"))return "cpu";if(s.contains("square")||s.contains("rounded")||s.contains("radius")||s.contains("border")||s.contains("button"))return "border";
        if(s.contains("grid")||s.contains("card")||s.contains("interface"))return "layout";if(s.contains("home")||s.contains("popular"))return "home";if(s.contains("search"))return "search";if(s.contains("folder")||s.contains("library"))return "library";
        if(s.contains("settings")||s.contains("options"))return "settings";if(s.contains("about")||s.contains("version")||s.contains("source")||s.contains("diagnostic"))return "info";if(s.contains("close")||s.contains("cancel"))return "close";if(s.contains("ok")||s.contains("done")||s.contains("apply")||s.contains("use this"))return "check";
        return fallback;
    }
}

/** Solid/outlined flat surfaces or raised/inset glossy surfaces, with live focus states. */
final class ThemeSurface extends Drawable {
    private final AfterburnerSurface burner;
    private final ThemeStyle theme;private final int color,border,sourceColor;private final float radius;private final boolean outlined,inset;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);private final RectF box=new RectF(),upper=new RectF(),inner=new RectF();private final Path clip=new Path();private Shader fill,shine;
    private boolean pressed,focused,enabled=true;private int alpha=255;private ColorFilter filter;
    ThemeSurface(ThemeStyle theme,int color,float radius,boolean outlined,int border,boolean inset){this.theme=theme;this.sourceColor=color;this.color=ThemePolicy.surfaceFill(color,theme.surface,theme.decorated,outlined);this.radius=radius;this.outlined=outlined;this.border=border;this.inset=inset;burner=theme.afterburner?new AfterburnerSurface(theme,this.color,border,radius,inset,AfterburnerSurface.PANEL):null;}
    @Override public ConstantState getConstantState(){return new ConstantState(){@Override public Drawable newDrawable(){return new ThemeSurface(theme,sourceColor,radius,outlined,border,inset);}@Override public int getChangingConfigurations(){return 0;}};}
    @Override protected void onBoundsChange(Rect bounds){
        if(burner!=null){burner.setBounds(bounds);return;}
        float unit=theme.density,edge=.65f*unit,height=Math.max(1,bounds.height()),amount=theme.gloss/100f;
        box.set(bounds.left+edge,bounds.top+edge,bounds.right-edge,bounds.bottom-edge);
        int top=ThemePolicy.blend(color,Color.WHITE,.29f*amount),bottom=ThemePolicy.blend(color,Color.BLACK,.20f*amount);
        if(inset){top=ThemePolicy.blend(color,Color.BLACK,.16f*amount);bottom=ThemePolicy.blend(color,Color.WHITE,.06f*amount);}
        fill=new LinearGradient(0,bounds.top,0,bounds.top+height,top,bottom,Shader.TileMode.CLAMP);
        float strength=outlined?.7f:1;
        shine=new LinearGradient(0,bounds.top,0,bounds.top+height*.58f,new int[]{ThemePolicy.alpha(Color.WHITE,(int)(105*amount*strength)),ThemePolicy.alpha(Color.WHITE,(int)(24*amount*strength)),Color.TRANSPARENT},new float[]{0,.8f,1},Shader.TileMode.CLAMP);
        upper.set(box);upper.bottom=box.top+box.height()*.51f;inner.set(box);inner.inset(1.2f*unit,1.2f*unit);clip.reset();clip.addRoundRect(box,radius,radius,Path.Direction.CW);
    }
    private void color(int value,int opacity){paint.setColor(value);paint.setAlpha(Color.alpha(value)*opacity/255);}
    @Override public void draw(Canvas canvas){
        if(burner!=null){burner.draw(canvas);return;}
        if(box.width()<=0||box.height()<=0)return;
        int opacity=enabled?alpha:Math.round(alpha*.42f),fillAlpha=opacity*Color.alpha(color)/255;float unit=theme.density;
        paint.setColorFilter(filter);paint.setStyle(Paint.Style.FILL);paint.setShader(null);
        if(ThemePolicy.paintSurface(theme.classic,outlined,fillAlpha)){color(color,opacity);if(theme.classic)paint.setShader(fill);canvas.drawRoundRect(box,radius,radius,paint);paint.setShader(null);}
        if(theme.classic&&!inset&&fillAlpha>0){int saved=canvas.save();canvas.clipPath(clip);color(Color.WHITE,fillAlpha);paint.setShader(shine);canvas.drawRect(upper,paint);paint.setShader(null);canvas.restoreToCount(saved);}
        if(pressed){color(ThemePolicy.alpha(theme.text,28),opacity);canvas.drawRoundRect(box,radius,radius,paint);}
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth((focused?1.6f:1.05f)*unit);color(focused?theme.accent:border,Math.round(opacity*(focused?1f:.92f)));canvas.drawRoundRect(box,radius,radius,paint);
        if(theme.classic&&fillAlpha>0&&inner.width()>0&&inner.height()>0){color(inset?ThemePolicy.blend(border,Color.BLACK,.45f):Color.WHITE,Math.round(fillAlpha*(inset?.25f:.40f)*theme.gloss/100f));paint.setStrokeWidth(.9f*unit);canvas.drawRoundRect(inner,Math.max(0,radius-unit),Math.max(0,radius-unit),paint);}
        paint.setShader(null);paint.setStyle(Paint.Style.FILL);
    }
    @Override public boolean isStateful(){return true;}
    @Override protected boolean onStateChange(int[] state){if(burner!=null){boolean changed=burner.setState(state);if(changed)invalidateSelf();return changed;}boolean p=false,f=false,e=false;for(int value:state){p|=value==android.R.attr.state_pressed;f|=value==android.R.attr.state_focused||value==android.R.attr.state_selected||value==android.R.attr.state_activated;e|=value==android.R.attr.state_enabled;}if(p==pressed&&f==focused&&e==enabled)return false;pressed=p;focused=f;enabled=e;invalidateSelf();return true;}
    @Override public void getOutline(Outline outline){outline.setRoundRect(getBounds(),radius);outline.setAlpha(1);}
    @Override public void setAlpha(int value){alpha=ThemePolicy.clamp(value,0,255);if(burner!=null)burner.setAlpha(alpha);invalidateSelf();}@Override public int getAlpha(){return alpha;}@Override public void setColorFilter(ColorFilter value){filter=value;if(burner!=null)burner.setColorFilter(value);invalidateSelf();}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

/** A persistent rim and optional glass reflection, drawn above asynchronous artwork. */
final class ThemeFrame extends Drawable {
    private final AfterburnerSurface burner;
    private final ThemeStyle theme;private final float radius;private final boolean glass;private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF outer=new RectF(),inner=new RectF(),reflection=new RectF();private final Path clip=new Path();private Shader shine;private float corner;private int alpha=255;
    ThemeFrame(ThemeStyle theme,float radius,boolean glass){this.theme=theme;this.radius=radius;this.glass=glass;burner=theme.afterburner?new AfterburnerSurface(theme,Color.TRANSPARENT,theme.accent,radius,false,AfterburnerSurface.FRAME):null;}
    @Override protected void onBoundsChange(Rect bounds){if(burner!=null){burner.setBounds(bounds);return;}float unit=theme.density;outer.set(bounds.left+.7f*unit,bounds.top+.7f*unit,bounds.right-.7f*unit,bounds.bottom-.7f*unit);inner.set(outer);inner.inset(1.05f*unit,1.05f*unit);corner=Math.min(radius,Math.max(0,Math.min(outer.width(),outer.height())/2));clip.reset();clip.addRoundRect(outer,corner,corner,Path.Direction.CW);reflection.set(outer);reflection.bottom=outer.top+outer.height()*.35f;shine=new LinearGradient(0,outer.top,0,Math.max(outer.top+1,reflection.bottom),ThemePolicy.alpha(Color.WHITE,Math.round(theme.gloss*.55f)),Color.TRANSPARENT,Shader.TileMode.CLAMP);}
    @Override public void draw(Canvas canvas){if(burner!=null){burner.draw(canvas);return;}if(!theme.classic||outer.width()<=0||outer.height()<=0)return;paint.setShader(null);paint.setStyle(Paint.Style.FILL);if(glass&&theme.gloss>0){int saved=canvas.save();canvas.clipPath(clip);paint.setColor(Color.WHITE);paint.setAlpha(alpha);paint.setShader(shine);canvas.drawRect(reflection,paint);paint.setShader(null);canvas.restoreToCount(saved);}paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.2f*theme.density);paint.setColor(ThemePolicy.blend(theme.surface,Color.BLACK,.65f));paint.setAlpha(Math.round(alpha*.85f));canvas.drawRoundRect(outer,corner,corner,paint);if(inner.width()>0&&inner.height()>0){paint.setStrokeWidth(.8f*theme.density);paint.setColor(Color.WHITE);paint.setAlpha(Math.round(alpha*.50f*theme.gloss/100f));canvas.drawRoundRect(inner,Math.max(0,corner-theme.density),Math.max(0,corner-theme.density),paint);}paint.setStyle(Paint.Style.FILL);}
    @Override public void setAlpha(int value){alpha=ThemePolicy.clamp(value,0,255);if(burner!=null)burner.setAlpha(alpha);invalidateSelf();}@Override public int getAlpha(){return alpha;}@Override public void setColorFilter(ColorFilter value){paint.setColorFilter(value);if(burner!=null)burner.setColorFilter(value);invalidateSelf();}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

final class ThemeThumb extends Drawable {
    private final ThemeStyle theme;private final int size;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final RectF outer=new RectF(),inner=new RectF();private Shader metal;private boolean enabled=true;private int alpha=255;
    ThemeThumb(ThemeStyle theme,int size){this.theme=theme;this.size=size;}
    @Override protected void onBoundsChange(Rect b){float padding=Math.max(1,b.width()*.08f);outer.set(b.left+padding,b.top+padding,b.right-padding,b.bottom-padding);inner.set(outer);inner.inset(1,1);metal=new LinearGradient(0,inner.top,0,Math.max(inner.top+1,inner.bottom),theme.afterburner?new int[]{0xff536879,0xff273440,0xff121b24,0xff425566}:new int[]{0xffffffff,0xffdbe0e6,0xffa0a9b6,0xffeff2f5},new float[]{0,.42f,.55f,1},Shader.TileMode.CLAMP);}
    @Override public void draw(Canvas canvas){int a=enabled?alpha:Math.round(alpha*.4f);p.setStyle(Paint.Style.FILL);p.setShader(null);if(theme.afterburner){p.setColor(theme.surface);p.setAlpha(a);canvas.drawOval(outer,p);p.setShader(metal);p.setColor(Color.WHITE);p.setAlpha(a);canvas.drawOval(inner,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.4f*theme.density);p.setColor(theme.accent);p.setAlpha(a);canvas.drawOval(outer,p);p.setStyle(Paint.Style.FILL);p.setColor(theme.ice);p.setAlpha(a);canvas.drawCircle(inner.centerX(),inner.centerY(),Math.max(1,inner.width()*.16f),p);}else if(theme.classic){p.setColor(0xff39414d);p.setAlpha(a);canvas.drawOval(outer,p);p.setColor(Color.WHITE);p.setAlpha(a);p.setShader(metal);canvas.drawOval(inner,p);p.setShader(null);p.setColor(theme.accent);p.setAlpha(a);canvas.drawCircle(inner.centerX(),inner.centerY(),Math.max(1,inner.width()*.13f),p);}else{p.setColor(theme.accent);p.setAlpha(a);canvas.drawOval(outer,p);}}
    @Override public boolean isStateful(){return true;}@Override protected boolean onStateChange(int[] state){boolean e=false;for(int v:state)e|=v==android.R.attr.state_enabled;if(e==enabled)return false;enabled=e;invalidateSelf();return true;}
    @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}@Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

final class ThemeSwitchTrack extends Drawable {
    private final ThemeStyle theme;private final int width,height;private boolean checked,enabled=true;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private int alpha=255;
    ThemeSwitchTrack(ThemeStyle theme,int width,int height){this.theme=theme;this.width=width;this.height=height;}
    @Override public void draw(Canvas canvas){Rect b=getBounds();RectF r=new RectF(b.left+1,b.top+1,b.right-1,b.bottom-1);int color=checked?theme.accent:theme.line;p.setStyle(Paint.Style.FILL);p.setColor(color);p.setAlpha(enabled?alpha:Math.round(alpha*.4f));if(theme.afterburner)p.setShader(new LinearGradient(r.left,0,Math.max(r.left+1,r.right),0,checked?theme.accent:theme.surface,checked?theme.hot:theme.line,Shader.TileMode.CLAMP));else if(theme.classic)p.setShader(new LinearGradient(0,r.top,0,Math.max(r.top+1,r.bottom),ThemePolicy.blend(color,Color.BLACK,.25f),ThemePolicy.blend(color,Color.WHITE,.12f),Shader.TileMode.CLAMP));canvas.drawRoundRect(r,r.height()/2,r.height()/2,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(ThemePolicy.blend(color,Color.BLACK,.28f));p.setAlpha(enabled?alpha:Math.round(alpha*.4f));canvas.drawRoundRect(r,r.height()/2,r.height()/2,p);}
    @Override public boolean isStateful(){return true;}@Override protected boolean onStateChange(int[] state){boolean c=false,e=false;for(int s:state){c|=s==android.R.attr.state_checked;e|=s==android.R.attr.state_enabled;}if(c==checked&&e==enabled)return false;checked=c;enabled=e;invalidateSelf();return true;}
    @Override public int getIntrinsicWidth(){return width;}@Override public int getIntrinsicHeight(){return height;}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}@Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

final class ThemeCheck extends Drawable {
    private final ThemeStyle theme;private final int size;private final boolean radio;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private boolean checked,enabled=true;private int alpha=255;
    ThemeCheck(ThemeStyle theme,int size,boolean radio){this.theme=theme;this.size=size;this.radio=radio;}
    @Override public void draw(Canvas c){int saved=c.save();Rect b=getBounds();c.translate(b.left,b.top);c.scale(b.width()/24f,b.height()/24f);float radius=radio?9:theme.classic?4:2;RectF r=new RectF(3,3,21,21);p.setStyle(Paint.Style.FILL);p.setColor(checked?theme.accent:theme.surface);p.setAlpha(enabled?alpha:Math.round(alpha*.4f));if(theme.afterburner)p.setShader(new LinearGradient(3,3,21,21,checked?theme.accent:theme.surface,checked?theme.hot:ThemePolicy.blend(theme.surface,Color.BLACK,.15f),Shader.TileMode.CLAMP));else if(theme.classic)p.setShader(new LinearGradient(0,3,0,21,ThemePolicy.blend(p.getColor(),Color.WHITE,.3f),ThemePolicy.blend(p.getColor(),Color.BLACK,.15f),Shader.TileMode.CLAMP));c.drawRoundRect(r,radius,radius,p);p.setShader(null);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.5f);p.setColor(checked?theme.accent:theme.muted);p.setAlpha(enabled?alpha:Math.round(alpha*.4f));c.drawRoundRect(r,radius,radius,p);if(checked){p.setColor(theme.onAccent);p.setAlpha(enabled?alpha:Math.round(alpha*.4f));p.setStrokeWidth(2);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);if(radio){p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,3.5f,p);}else{Path tick=new Path();tick.moveTo(7,12);tick.lineTo(10.5f,16);tick.lineTo(17,8);c.drawPath(tick,p);}}c.restoreToCount(saved);}
    @Override public boolean isStateful(){return true;}@Override protected boolean onStateChange(int[] state){boolean c=false,e=false;for(int s:state){c|=s==android.R.attr.state_checked;e|=s==android.R.attr.state_enabled;}if(c==checked&&e==enabled)return false;checked=c;enabled=e;invalidateSelf();return true;}
    @Override public int getIntrinsicWidth(){return size;}@Override public int getIntrinsicHeight(){return size;}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}@Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}

final class ThemeDot extends Drawable {
    private final ThemeStyle theme;private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private int alpha=255;
    ThemeDot(ThemeStyle theme){this.theme=theme;}
    @Override public void draw(Canvas c){Rect b=getBounds();float x=b.exactCenterX(),y=b.exactCenterY(),radius=Math.min(b.width(),b.height())*.43f;p.setStyle(Paint.Style.FILL);if(theme.afterburner&&theme.glow>0){p.setColor(theme.accent);p.setAlpha(Math.round(alpha*.18f*theme.glow/100f));c.drawCircle(x,y,radius*1.16f,p);}p.setColor(theme.accent);p.setAlpha(alpha);if(theme.afterburner)p.setShader(new LinearGradient(x-radius,y-radius,x+radius,y+radius,theme.hot,theme.accent,Shader.TileMode.CLAMP));else if(theme.classic)p.setShader(new LinearGradient(0,y-radius,0,y+radius,ThemePolicy.blend(theme.accent,Color.WHITE,.25f),ThemePolicy.blend(theme.accent,Color.BLACK,.18f),Shader.TileMode.CLAMP));c.drawCircle(x,y,radius,p);p.setShader(null);if(theme.classic){p.setColor(0x99ffffff);p.setAlpha(Math.min(alpha,150));c.drawOval(x-radius*.55f,y-radius*.8f,x+radius*.55f,y-radius*.05f,p);}}
    @Override public void setAlpha(int a){alpha=a;invalidateSelf();}@Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}@Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
