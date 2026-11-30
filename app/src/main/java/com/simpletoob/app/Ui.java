package com.simpletoob.app;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.view.*;
import android.widget.*;
import java.util.*;

final class Ui {
    final Activity context;final Prefs prefs;final float fontScale;final ThemeStyle theme;
    final boolean dark,square;final int bg,surface,text,muted,accent,onAccent,line;
    private LinearLayout installedRoot;
    private final java.util.WeakHashMap<View,Boolean> dialogStyled=new java.util.WeakHashMap<>();
    Ui(Activity activity,Prefs p){context=activity;prefs=p;fontScale=Math.max(.8f,Math.min(1.6f,p.number("font_scale",100)/100f));square=p.flag("square_buttons",false);String mode=p.text("theme","System");dark=mode.equals("Dark")||mode.equals("System")&&(activity.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;theme=new ThemeStyle(p,dark,activity.getResources().getDisplayMetrics().density);bg=theme.bg;surface=theme.surface;text=theme.text;muted=theme.muted;accent=theme.accent;onAccent=theme.onAccent;line=theme.line;}
    String tr(int id,Object...args){return I18n.get(context,id,args);}
    int dp(float n){return (int)(n*context.getResources().getDisplayMetrics().density+.5f);}
    private int radius(){return square?0:ThemePolicy.clamp(prefs.number("button_radius",16),0,28);}
    private GradientDrawable mask(int radius){GradientDrawable d=new GradientDrawable();d.setColor(Color.WHITE);d.setCornerRadius(dp(radius));return d;}
    Drawable rounded(int color,int radius){return new ThemeSurface(theme,color,dp(radius),false,Color.alpha(color)==0?Color.TRANSPARENT:ThemePolicy.blend(color,theme.dark?Color.WHITE:Color.BLACK,.15f),false);}
    Drawable background(){if(theme.afterburner)return new AfterburnerSurface(theme,bg,line,0,false,AfterburnerSurface.BACKGROUND);if(!theme.classic||bg==Color.BLACK)return new ColorDrawable(bg);return new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{ThemePolicy.blend(bg,Color.WHITE,theme.dark?.035f:.005f),bg,ThemePolicy.blend(bg,Color.BLACK,theme.dark?0:.035f)});}
    Drawable panel(){return new ThemeSurface(theme,surface,0,false,line,false);}
    Drawable chrome(){if(theme.afterburner)return new AfterburnerSurface(theme,theme.chrome,line,0,false,AfterburnerSurface.CHROME);return theme.classic?new ThemeSurface(theme,theme.chrome,0,false,ThemePolicy.blend(theme.chrome,Color.BLACK,.38f),false):new ColorDrawable(bg);}
    void title(TextView title){if(theme.afterburner){title.setTextColor(theme.chromeText);compound(title,"afterburner",theme.ice,19);if(theme.glow>0)title.setShadowLayer(dp(2)*theme.glow/100f,0,0,ThemePolicy.alpha(accent,130));}else if(theme.classic){title.setTextColor(theme.chromeText);title.setShadowLayer(dp(.7f),0,dp(.8f),ThemePolicy.luminance(theme.chromeText)>.5?0xb3000000:0xb3ffffff);}}
    void artwork(View view,int corner){view.setBackground(rounded(surface,corner));view.setClipToOutline(true);view.setForeground(theme.decorated?new ThemeFrame(theme,dp(corner),true):null);}
    void card(View view){if(!theme.decorated){view.setForeground(null);return;}view.setBackground(touch(surface,square?0:14));view.setForeground(new ThemeFrame(theme,dp(square?0:14),false));view.setDuplicateParentStateEnabled(true);}
    void cardRow(View view){int left=view.getPaddingLeft(),top=view.getPaddingTop(),right=view.getPaddingRight(),bottom=view.getPaddingBottom();if(!theme.decorated){view.setBackground(touch(Color.TRANSPARENT,0));view.setForeground(null);}else{int corner=square?0:12;view.setBackground(new InsetDrawable(touch(surface,corner),dp(8),dp(3),dp(8),dp(3)));view.setForeground(new InsetDrawable(new ThemeFrame(theme,dp(corner),false),dp(8),dp(3),dp(8),dp(3)));}view.setPadding(left,top,right,bottom);}
    Drawable searchSurface(){return new ThemeSurface(theme,surface,dp(square?0:24),false,line,true);}

    LinearLayout column(){LinearLayout l=new LinearLayout(context);l.setOrientation(LinearLayout.VERTICAL);return l;}
    LinearLayout row(){LinearLayout l=new LinearLayout(context);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView text(String value,int sp,int color){TextView t=new TextView(context);t.setText(value);t.setTextSize(sp*fontScale);t.setTypeface(Typeface.create(prefs.text("font_family","sans-serif"),Typeface.NORMAL));t.setTextColor(color);t.setLineSpacing(dp(3),1f);return t;}
    TextView heading(String value,int sp){TextView t=text(value,sp,text);t.setTypeface(Typeface.create(prefs.text("font_family","sans-serif").equals("sans-serif")?"sans-serif-medium":prefs.text("font_family","sans-serif"),Typeface.NORMAL));if(theme.classic)t.setShadowLayer(dp(.45f),0,dp(.65f),dark?0xb3000000:0xb3ffffff);return t;}
    TextView note(String value){TextView t=text(value,14,muted);t.setPadding(0,dp(8),0,dp(12));return t;}
    Drawable touch(int color,int radius){return new RippleDrawable(ColorStateList.valueOf(ThemePolicy.alpha(text,32)),rounded(color,radius),mask(radius));}
    AppIcons glyph(String key,int color){return new AppIcons(key,color,theme,dp(24));}
    String labelIcon(String label,String fallback){return IconArt.label(I18n.source(context,label),fallback);}
    private void compound(TextView view,String key,int color,int size){if(key==null||key.isEmpty()){view.setCompoundDrawablesRelative(null,null,null,null);return;}AppIcons icon=glyph(key,color);icon.setBounds(0,0,dp(size),dp(size));view.setCompoundDrawablesRelative(icon,null,null,null);view.setCompoundDrawablePadding(dp(8));}
    private int buttonInk(boolean primary){int fill=ThemePolicy.controlFace(primary?accent:surface,surface,theme.decorated,theme.outlined);return primary&&!theme.outlined?ThemePolicy.readable(onAccent,fill,theme.afterburner?5.2:4.5):primary?ThemePolicy.readable(accent,fill,theme.afterburner?5.2:4.5):ThemePolicy.readable(text,fill,4.5);}
    private Drawable buttonSurface(boolean primary,int corner){int foreground=buttonInk(primary);return new RippleDrawable(ColorStateList.valueOf(ThemePolicy.alpha(foreground,32)),new ThemeSurface(theme,primary?accent:surface,dp(corner),theme.outlined,primary?ThemePolicy.readable(accent,surface,3):line,false),mask(corner));}
    void styleButton(Button button,boolean primary){
        int foreground=buttonInk(primary);button.setTag(R.id.button_primary,primary);button.setAllCaps(false);button.setTextSize(14*fontScale);button.setTypeface(Typeface.create(prefs.text("font_family","sans-serif"),Typeface.NORMAL));button.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled},new int[]{}},new int[]{ThemePolicy.alpha(foreground,100),foreground}));
        button.setBackground(buttonSurface(primary,radius()));button.setBackgroundTintList(null);button.setStateListAnimator(null);button.setMinWidth(0);button.setMinimumWidth(0);button.setMinHeight(dp(48));button.setMinimumHeight(dp(48));button.setPadding(dp(14),dp(8),dp(14),dp(8));
        if(theme.classic)button.setShadowLayer(dp(.5f),0,dp(.6f),ThemePolicy.alpha(ThemePolicy.luminance(foreground)>.5?Color.BLACK:Color.WHITE,110));
        compound(button,labelIcon(button.getText().toString(),"action"),foreground,theme.classicIcons?22:19);
    }
    Button actionButton(String key,String label,boolean primary,Runnable action){Button button=button(label,primary,action);compound(button,key,buttonInk(primary),theme.classicIcons?22:19);return button;}
    Button segment(String key,String label,boolean selected,Runnable action){Button button=actionButton(key,label,selected,action);button.setSelected(selected);return button;}
    void selected(Button button,boolean selected){if(!Objects.equals(button.getTag(R.id.button_primary),selected))styleButton(button,selected);button.setSelected(selected);}
    Button button(String label,boolean filled,Runnable action){Button b=new Button(context);b.setText(label);styleButton(b,filled);b.setOnClickListener(v->action.run());return b;}
    Button quiet(String label,Runnable action){return button(label,false,action);}
    Button chip(String icon,String label,Runnable action){Button b=button(label,false,action);b.setSingleLine(true);b.setEllipsize(android.text.TextUtils.TruncateAt.END);if(icon!=null)compound(b,icon,buttonInk(false),theme.classicIcons?22:19);return b;}
    void leadingIcon(TextView view,String key,int color,int size){compound(view,key,color,size);}
    Button mediaButton(String key,String label,Runnable action){Button b=button(label,false,action);b.setTextColor(Color.WHITE);AppIcons icon=glyph(key,Color.WHITE);icon.setBounds(0,0,dp(20),dp(20));b.setCompoundDrawablesRelative(null,icon,null,null);b.setCompoundDrawablePadding(dp(2));b.setTextSize(12*fontScale);b.setPadding(dp(6),dp(3),dp(6),dp(3));b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),new ThemeSurface(theme,0x88303030,dp(square?0:12),false,0x55ffffff,false),mask(square?0:12)));return b;}
    ImageButton icon(String icon,String label,Runnable action){ImageButton button=new ImageButton(context);button.setImageDrawable(glyph(icon,text));button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);button.setPadding(dp(11),dp(11),dp(11),dp(11));button.setBackground(theme.decorated?buttonSurface(false,square?0:12):touch(Color.TRANSPARENT,square?0:24));button.setBackgroundTintList(null);button.setContentDescription(label);button.setOnClickListener(view->action.run());button.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));return button;}
    ImageButton searchAction(String key,String label,Runnable action){ImageButton button=icon(key,label,action);button.setBackground(touch(Color.TRANSPARENT,square?0:24));return button;}
    ImageButton transportIcon(String key,String label,boolean primary,Runnable action){ImageButton button=icon(key,label,action);if(theme.decorated){button.setBackground(buttonSurface(primary,square?0:primary?32:24));int padding=primary?18:12;button.setPadding(dp(padding),dp(padding),dp(padding),dp(padding));}transportGlyph(button,key,primary);return button;}
    void transportGlyph(ImageButton button,String key,boolean primary){if(Objects.equals(button.getTag(R.id.transport_key),key))return;button.setTag(R.id.transport_key,key);button.setImageDrawable(theme.classic?new AppIcons(key,buttonInk(primary),theme,dp(primary?28:22),true):glyph(key,primary?accent:text));}
    LinearLayout toolbar(String title,Runnable back){LinearLayout bar=row();bar.setPadding(dp(8),dp(3),dp(8),dp(3));bar.setBackground(chrome());bar.addView(icon("back",I18n.text(context,"Back"),back));TextView name=heading(title,18);title(name);name.setPadding(dp(8),0,0,0);bar.addView(name,new LinearLayout.LayoutParams(0,-2,1));return bar;}
    void divider(LinearLayout parent){View d=new View(context);d.setBackgroundColor(line);parent.addView(d,new LinearLayout.LayoutParams(-1,dp(1)));}
    void addChip(LinearLayout row,View child){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.setMarginEnd(dp(8));row.addView(child,lp);}
    LinearLayout item(String icon,String title,String subtitle,Runnable action){LinearLayout row=row();row.setPadding(dp(12),dp(12),dp(8),dp(12));row.setMinimumHeight(dp(64));row.setBackground(touch(theme.decorated?surface:Color.TRANSPARENT,square?0:12));if(theme.decorated)row.setForeground(new ThemeFrame(theme,dp(square?0:12),false));ImageView symbol=new ImageView(context);symbol.setImageDrawable(glyph(icon,text));row.addView(symbol,new LinearLayout.LayoutParams(dp(26),dp(26)));LinearLayout labels=column();labels.setPadding(dp(14),0,dp(8),0);labels.addView(heading(title,16));if(subtitle!=null&&!subtitle.isEmpty()){TextView note=text(subtitle,13,muted);note.setPadding(0,dp(3),0,0);labels.addView(note);}row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));ImageView chevron=new ImageView(context);chevron.setImageDrawable(glyph("chevron",muted));row.addView(chevron,new LinearLayout.LayoutParams(dp(18),dp(18)));row.setOnClickListener(v->action.run());row.setFocusable(true);return row;}
    EditText input(String hint){EditText e=new EditText(context);e.setHint(hint);e.setTextSize(16*fontScale);e.setTypeface(Typeface.create(prefs.text("font_family","sans-serif"),Typeface.NORMAL));e.setTextColor(text);e.setHintTextColor(muted);e.setHighlightColor(ThemePolicy.alpha(accent,85));if(Build.VERSION.SDK_INT>=29&&e.getTextCursorDrawable()!=null){Drawable cursor=e.getTextCursorDrawable().mutate();cursor.setTint(accent);e.setTextCursorDrawable(cursor);}e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4096)});e.setSingleLine(true);e.setPadding(dp(16),dp(12),dp(16),dp(12));e.setBackground(new ThemeSurface(theme,surface,dp(radius()),false,line,true));return e;}
    EditText searchInput(String hint){EditText field=input(hint);field.setBackground(null);field.setPadding(dp(8),0,dp(8),0);field.setIncludeFontPadding(false);field.setGravity(Gravity.CENTER);field.setEllipsize(android.text.TextUtils.TruncateAt.END);field.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence text,int start,int count,int after){}public void onTextChanged(CharSequence text,int start,int before,int count){}public void afterTextChanged(android.text.Editable text){int gravity=Gravity.CENTER_VERTICAL|(text.length()==0?Gravity.CENTER_HORIZONTAL:Gravity.START);if(field.getGravity()!=gravity)field.setGravity(gravity);}});return field;}
    Switch switchControl(){Switch s=new Switch(context);s.setThumbTintList(null);s.setTrackTintList(null);s.setThumbDrawable(new ThemeThumb(theme,dp(26)));s.setTrackDrawable(new ThemeSwitchTrack(theme,dp(48),dp(24)));s.setSplitTrack(false);s.setSwitchMinWidth(dp(48));s.setShowText(false);s.setPadding(dp(6),dp(4),0,dp(4));return s;}
    private Drawable progressTrack(){GradientDrawable back=new GradientDrawable();back.setColor(line);back.setCornerRadius(dp(4));back.setSize(dp(100),dp(4));GradientDrawable progress=new GradientDrawable(theme.afterburner?GradientDrawable.Orientation.LEFT_RIGHT:GradientDrawable.Orientation.TOP_BOTTOM,new int[]{theme.afterburner?accent:theme.classic?ThemePolicy.blend(accent,Color.WHITE,.25f):accent,theme.afterburner?theme.hot:theme.classic?ThemePolicy.blend(accent,Color.BLACK,.15f):accent});progress.setCornerRadius(dp(4));progress.setSize(dp(100),dp(4));ClipDrawable clip=new ClipDrawable(progress,Gravity.START,ClipDrawable.HORIZONTAL);LayerDrawable layers=new LayerDrawable(new Drawable[]{back,clip});layers.setId(0,android.R.id.background);layers.setId(1,android.R.id.progress);layers.setLayerHeight(0,dp(4));layers.setLayerHeight(1,dp(4));layers.setLayerGravity(0,Gravity.CENTER_VERTICAL|Gravity.FILL_HORIZONTAL);layers.setLayerGravity(1,Gravity.CENTER_VERTICAL|Gravity.FILL_HORIZONTAL);return layers;}
    SeekBar seekbar(){SeekBar s=new SeekBar(context);s.setProgressTintList(null);s.setThumbTintList(null);s.setProgressDrawable(progressTrack());s.setThumb(new ThemeThumb(theme,dp(24)));s.setSplitTrack(false);s.setMinimumHeight(dp(40));s.setPadding(dp(12),dp(8),dp(12),dp(8));return s;}
    ProgressBar progress(boolean horizontal){ProgressBar p=horizontal?new ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal):new ProgressBar(context);if(horizontal)p.setProgressDrawable(progressTrack());else p.setIndeterminateTintList(ColorStateList.valueOf(accent));return p;}
    View unreadDot(){View dot=new View(context);dot.setBackground(new ThemeDot(theme));dot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return dot;}
    ScrollView scroll(){ScrollView view=new ScrollView(context);if(Build.VERSION.SDK_INT>=29)view.setEdgeEffectColor(accent);return view;}
    HorizontalScrollView horizontalScroll(){HorizontalScrollView view=new HorizontalScrollView(context);if(Build.VERSION.SDK_INT>=29)view.setEdgeEffectColor(accent);return view;}
    ListView list(){ListView list=new ListView(context);list.setSelector(touch(Color.TRANSPARENT,0));list.setCacheColorHint(Color.TRANSPARENT);if(Build.VERSION.SDK_INT>=29)list.setEdgeEffectColor(accent);return list;}
    void space(LinearLayout parent,int height){View v=new View(context);parent.addView(v,new LinearLayout.LayoutParams(1,dp(height)));}
    void padded(LinearLayout l){int n=ThemePolicy.clamp(prefs.number("panel_padding",20),8,32);l.setPadding(dp(n),dp(16),dp(n),dp(16));}
    AlertDialog.Builder dialog(){return new ThemedDialogBuilder();}
    private final class ThemedDialogBuilder extends AlertDialog.Builder {
        private String icon="action";
        ThemedDialogBuilder(){super(Ui.this.context);}
        @Override public AlertDialog.Builder setTitle(CharSequence title){icon=labelIcon(title==null?"":title.toString(),"info");super.setIcon(glyph(icon,text));return super.setTitle(title);}
        @Override public AlertDialog.Builder setTitle(int title){return setTitle(context.getText(title));}
        @Override public AlertDialog.Builder setItems(CharSequence[] items,DialogInterface.OnClickListener listener){return super.setAdapter(new Choices(items,false,icon),listener);}
        @Override public AlertDialog.Builder setSingleChoiceItems(CharSequence[] items,int checked,DialogInterface.OnClickListener listener){return super.setSingleChoiceItems(new Choices(items,true,icon),checked,listener);}
        @Override public AlertDialog create(){AlertDialog dialog=super.create();if(dialog.getWindow()!=null){dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);dialog.getWindow().setDimAmount(0);}dialog.setOnShowListener(ignored->styleDialog(dialog));return dialog;}
    }
    private final class Choices extends BaseAdapter {
        final CharSequence[] items;final boolean single;final String fallback;
        Choices(CharSequence[] items,boolean single,String fallback){this.items=items;this.single=single;this.fallback=fallback;}
        public int getCount(){return items.length;}public Object getItem(int at){return items[at];}public long getItemId(int at){return at;}
        public View getView(int at,View old,ViewGroup parent){TextView label;if(single){CheckedTextView checked=old instanceof CheckedTextView?(CheckedTextView)old:new CheckedTextView(context);checked.setCheckMarkDrawable(new ThemeCheck(theme,dp(25),true));label=checked;}else label=old instanceof TextView?(TextView)old:new TextView(context);String value=items[at].toString();boolean selected=value.endsWith(" ✓");if(selected)value=value.substring(0,value.length()-2);label.setText(value);label.setTextSize(15*fontScale);label.setTypeface(Typeface.create(prefs.text("font_family","sans-serif"),Typeface.NORMAL));label.setTextColor(text);label.setPadding(dp(20),dp(12),dp(18),dp(12));label.setMinHeight(dp(50));label.setGravity(Gravity.CENTER_VERTICAL);compound(label,labelIcon(value,fallback),text,theme.classicIcons?24:21);if(selected){Drawable check=glyph("check",accent);check.setBounds(0,0,dp(20),dp(20));Drawable[] current=label.getCompoundDrawablesRelative();label.setCompoundDrawablesRelative(current[0],null,check,null);}label.setBackground(touch(theme.decorated?surface:Color.TRANSPARENT,0));return label;}
    }
    void styleDialog(AlertDialog dialog){Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawable(new ThemeSurface(theme,surface,dp(square?0:18),false,line,false));int width=Build.VERSION.SDK_INT>=30?context.getWindowManager().getCurrentWindowMetrics().getBounds().width():context.getResources().getDisplayMetrics().widthPixels;w.setLayout(Math.min(width-dp(32),dp(560)),ViewGroup.LayoutParams.WRAP_CONTENT);w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(0);for(String name:new String[]{"parentPanel","topPanel","contentPanel","customPanel","buttonPanel"}){int id=context.getResources().getIdentifier(name,"id","android");View panel=id==0?null:dialog.findViewById(id);if(panel!=null)panel.setBackgroundColor(Color.TRANSPARENT);}styleDialogTree(w.getDecorView());}
        for(int id:new int[]{DialogInterface.BUTTON_POSITIVE,DialogInterface.BUTTON_NEGATIVE,DialogInterface.BUTTON_NEUTRAL}){Button b=dialog.getButton(id);if(b!=null)styleButton(b,id==DialogInterface.BUTTON_POSITIVE);}
        ListView list=dialog.getListView();if(list!=null){list.setSelector(touch(Color.TRANSPARENT,0));list.setDivider(new ColorDrawable(line));list.setDividerHeight(dp(1));list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener(){public void onChildViewAdded(View parent,View child){styleDialogTree(child);}public void onChildViewRemoved(View parent,View child){}});}
    }
    private void styleDialogTree(View view){if(!dialogStyled.containsKey(view)){dialogStyled.put(view,true);if(view instanceof TextView&&!(view instanceof EditText)&&!(view instanceof Button)){TextView t=(TextView)view;t.setTextColor(text);t.setTypeface(Typeface.create(prefs.text("font_family","sans-serif"),Typeface.NORMAL));}if(view instanceof CheckedTextView){CheckedTextView t=(CheckedTextView)view;t.setCheckMarkDrawable(new ThemeCheck(theme,dp(25),true));}}
        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)styleDialogTree(group.getChildAt(i));}}
    void restoreScroll(ScrollView scroll,int position){scroll.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){if(scroll.getViewTreeObserver().isAlive())scroll.getViewTreeObserver().removeOnPreDrawListener(this);scroll.scrollTo(0,Math.max(0,position));return true;}});}
    void resumeRoot(){LinearLayout root=installedRoot;if(root==null)return;root.post(()->{if(!root.isAttachedToWindow())return;root.requestApplyInsets();root.requestLayout();root.invalidate();});}
    void root(LinearLayout root) {
        installedRoot=root;
        root.setBackground(background());
        root.setOnApplyWindowInsetsListener((v,insets)-> {
            if(android.os.Build.VERSION.SDK_INT>=30) {
                android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                int keyboard=insets.getInsets(WindowInsets.Type.ime()).bottom;
                v.setPadding(safe.left,safe.top,safe.right,Math.max(safe.bottom,keyboard));
                return WindowInsets.CONSUMED;
            }
            v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        // Install content before touching decor-dependent window APIs. The Razr's
        // PhoneWindow.getInsetsController() throws when its decor is still null.
        context.setContentView(root,new android.view.ViewGroup.LayoutParams(-1,-1));
        if(android.os.Build.VERSION.SDK_INT>=30)context.getWindow().setDecorFitsSystemWindows(false);
        else context.getWindow().getDecorView().setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                |(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        context.getWindow().setStatusBarColor(bg); context.getWindow().setNavigationBarColor(bg);
        // View.post waits for attachment when needed. Use the attached View's
        // controller so there is no early PhoneWindow controller lookup.
        root.post(() -> {
            if(!root.isAttachedToWindow())return;
            if(android.os.Build.VERSION.SDK_INT>=30) {
                android.view.WindowInsetsController controller=root.getWindowInsetsController();
                if(controller!=null)controller.setSystemBarsAppearance(
                    dark?0:android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
            root.requestApplyInsets();
        });
    }
}
