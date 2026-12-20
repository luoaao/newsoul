package dev.local.newsoul;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.ArrayList;
import java.util.List;

/** Presentation counterpart of Soul's LoveBoard; all actions belong to the plugin session. */
final class AiReplyBoard extends LinearLayout {
    interface Actions {
        void mode(AiWritingRules.Mode mode);
        void style(AiWritingRules.Choice choice);
        void pickStyle();
        void settings(); void details(); void restore(); void clear(); void send();
    }
    final SettingsUi.MenuPanel panel;
    final Actions actions;
    final TextView replyTab, rewriteTab, style, insight, status, restore, clear, send;
    /** The refresh control owned by the session; the board only swaps its drawable. */
    final TextView generate;
    final LinearLayout tabs, body, rewriteActions;
    final ScrollView scroller;
    final LinearLayout results;
    final List<View> interactive=new ArrayList<>();
    AiWritingRules.Mode mode=AiWritingRules.Mode.REPLY;
    AiWritingRules.Style selected=AiWritingRules.Style.DEFAULT;
    /** The effective choice: a preset, or one of the user's own styles. Drives header and grid. */
    AiWritingRules.Choice choice=AiWritingRules.Choice.preset(AiWritingRules.Style.DEFAULT);
    java.util.List<AiWritingRules.Choice> choices=java.util.Collections.emptyList();
    final int accent=0xff884dff;
    final int background, card;

    AiReplyBoard(SettingsUi.MenuPanel panel,LinearLayout results,TextView status,TextView generate,Actions actions) {
        super(panel.context);this.panel=panel;this.results=results;this.status=status;this.actions=actions;
        this.generate=generate;
        background=AiReplyComponents.hostColor(panel,panel.dark?"color_s_09_dark":"color_s_05_light",panel.dark?0xff12121f:0xfffefefe);
        card=AiReplyComponents.hostColor(panel,"color_s_04",panel.dark?0xff282838:0xffededed);
        setOrientation(VERTICAL);setPadding(dp(16),dp(4),dp(16),dp(4));panel.appearance.hostBoardSurface(this,background,0,0);
        LinearLayout header=new LinearLayout(getContext());header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text("灵感回复",14);header.addView(title,new LayoutParams(-2,dp(44)));
        insight=text("回复思路",11);insight.setTextColor(accent);insight.setPadding(dp(8),0,dp(8),0);
        surface(insight,background,18,accent);insight.setOnClickListener(v->actions.details());insight.setContentDescription("查看回复思路");
        LayoutParams cp=new LayoutParams(-2,dp(28));cp.leftMargin=dp(6);header.addView(insight,cp);interactive.add(insight);
        header.addView(new View(getContext()),new LayoutParams(0,1,1));
        TextView settings=icon("设置","c_ct_aigc_board_setting_icon",actions::settings);
        header.addView(settings,new LayoutParams(dp(48),dp(48)));
        // Text plus icon: the refresh action is the primary control and must be readable as a word.
        generate.setTextSize(12);generate.setGravity(Gravity.CENTER_VERTICAL);generate.setSingleLine(true);
        generate.setPadding(dp(4),0,dp(2),0);
        Drawable refresh=AiReplyComponents.hostDrawable(panel,"c_ct_aigc_board_refresh_icon");
        if(refresh!=null){refresh.setBounds(0,0,dp(18),dp(18));generate.setCompoundDrawables(refresh,null,null,null);
            generate.setCompoundDrawablePadding(dp(3));}
        header.addView(generate,new LayoutParams(-2,dp(48)));addView(header,new LayoutParams(-1,-2));
        LinearLayout navigation=new LinearLayout(getContext());navigation.setGravity(Gravity.CENTER_VERTICAL);
        tabs=new LinearLayout(getContext());tabs.setPadding(dp(2),dp(2),dp(2),dp(2));surface(tabs,card,24,0);
        replyTab=text("帮我回复",13);rewriteTab=text("帮我改写",13);
        SettingsUi.singleChoiceGroup(tabs,title,2);
        TextView[] options={replyTab,rewriteTab};
        for(int i=0;i<2;i++) {final int index=i;TextView tab=options[i];
            tab.setPadding(dp(8),0,dp(8),0);SettingsUi.singleChoiceOption(tab,i);
            tab.setOnClickListener(v->actions.mode(index==0?AiWritingRules.Mode.REPLY:AiWritingRules.Mode.REWRITE));
            tabs.addView(tab,new LayoutParams(0,dp(44),1));interactive.add(tab);
        }
        navigation.addView(tabs,new LayoutParams(0,-2,1.4f));
        style=text("默认风格",12);style.setTextColor(accent);style.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        style.setPadding(dp(8),0,0,0);style.setOnClickListener(v->actions.pickStyle());interactive.add(style);
        navigation.addView(style,new LayoutParams(0,dp(48),1));
        addView(navigation,new LayoutParams(-1,-2));
        body=new LinearLayout(getContext());body.setOrientation(HORIZONTAL);
        scroller=new ScrollView(getContext());scroller.setFillViewport(false);scroller.setClipToPadding(false);
        scroller.setPadding(0,dp(8),0,dp(4));body.addView(scroller,new LayoutParams(0,-1,1));
        rewriteActions=new LinearLayout(getContext());rewriteActions.setOrientation(VERTICAL);rewriteActions.setPadding(dp(8),dp(8),0,dp(4));
        restore=side("还原",actions::restore);clear=side("清空",actions::clear);send=side("发送",actions::send);
        rewriteActions.addView(restore,new LayoutParams(-1,0,1));
        LayoutParams gap=new LayoutParams(-1,0,1);gap.topMargin=dp(8);rewriteActions.addView(clear,gap);
        LayoutParams sp=new LayoutParams(-1,0,2);sp.topMargin=dp(8);rewriteActions.addView(send,sp);
        body.addView(rewriteActions,new LayoutParams(dp(78),-1));
        // Height follows the content instead of a fixed 210dp: one candidate no longer leaves
        // empty space, and the dock still clamps the total to its own maximum.
        body.setMinimumHeight(dp(150));
        addView(body,new LayoutParams(-1,-2));
        status.setPadding(0,dp(4),0,0);status.setTextSize(13);status.setGravity(Gravity.CENTER);status.setMinHeight(dp(32));status.setMaxLines(3);
        addView(status,new LayoutParams(-1,-2));renderMode();
    }
    void mode(AiWritingRules.Mode mode,AiWritingRules.Choice choice,java.util.List<AiWritingRules.Choice> choices) {
        this.mode=mode;this.choice=choice==null?AiWritingRules.Choice.preset(AiWritingRules.Style.DEFAULT):choice;
        this.choices=choices==null?java.util.Collections.emptyList():choices;
        renderMode();
    }
    void selected(AiWritingRules.Choice value) {
        choice=value==null?AiWritingRules.Choice.preset(AiWritingRules.Style.DEFAULT):value;renderMode();
    }
    void result(AiReplyRules.Result result) {
        insight.setContentDescription(result==null?"查看回复思路":result.interestLabel()+"，查看回复思路");
    }
    /**
     * Swap the refresh glyph for a spinning ring while a request is in flight. The label already
     * says 生成中; the motion keeps a slow model from looking frozen. No layout change: the
     * drawable occupies exactly the slot the refresh icon had.
     */
    void spinning(boolean active) {
        if(generate==null)return;
        if(active){
            if(spin==null)spin=new SpinDrawable(accent,dp(18));
            spin.start();
            generate.setCompoundDrawables(spin,null,null,null);
        }else{
            if(spin!=null)spin.stop();
            Drawable refresh=AiReplyComponents.hostDrawable(panel,"c_ct_aigc_board_refresh_icon");
            if(refresh!=null){refresh.setBounds(0,0,dp(18),dp(18));generate.setCompoundDrawables(refresh,null,null,null);}
        }
    }
    private SpinDrawable spin;

    /** Minimal indeterminate ring: an arc that rotates itself while a request is running. */
    private static final class SpinDrawable extends Drawable implements Runnable {
        final android.graphics.Paint stroke;
        final int size;
        float angle;
        boolean running;
        SpinDrawable(int color,int size){
            this.size=size;
            stroke=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            stroke.setStyle(android.graphics.Paint.Style.STROKE);
            stroke.setStrokeWidth(Math.max(2f,size/9f));
            stroke.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            stroke.setColor(color);
            setBounds(0,0,size,size);
        }
        void start(){if(running)return;running=true;invalidateSelf();}
        void stop(){running=false;}
        @Override public void draw(android.graphics.Canvas canvas){
            int inset=Math.round(stroke.getStrokeWidth()/2f);
            android.graphics.RectF box=new android.graphics.RectF(inset,inset,size-inset,size-inset);
            float sweep=280f;
            canvas.drawArc(box,angle,sweep,false,stroke);
        }
        @Override public void run(){
            if(!running)return;
            angle=(angle+12f)%360f;
            invalidateSelf();
            scheduleSelf(this,android.os.SystemClock.uptimeMillis()+16L);
        }
        @Override public void setAlpha(int alpha){stroke.setAlpha(alpha);}
        @Override public void setColorFilter(android.graphics.ColorFilter filter){stroke.setColorFilter(filter);}
        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
        @Override public int getIntrinsicWidth(){return size;}
        @Override public int getIntrinsicHeight(){return size;}
    }
    void busy(boolean busy) {
        for(View view:interactive)view.setEnabled(!busy);
        restore.setEnabled(!busy&&restore.isActivated());clear.setEnabled(!busy&&clear.isActivated());send.setEnabled(!busy&&send.isActivated());
        restore.setAlpha(restore.isEnabled()?1f:.35f);clear.setAlpha(clear.isEnabled()?1f:.35f);send.setAlpha(send.isEnabled()?1f:.35f);
    }
    void draftActions(boolean canRestore,boolean hasText,boolean canSend,boolean busy) {
        restore.setActivated(canRestore);clear.setActivated(hasText);send.setActivated(canSend);busy(busy);
    }
    private void renderMode() {
        replyTab.setSelected(mode==AiWritingRules.Mode.REPLY);rewriteTab.setSelected(mode==AiWritingRules.Mode.REWRITE);
        surface(replyTab,mode==AiWritingRules.Mode.REPLY?background:card,24,0);
        surface(rewriteTab,mode==AiWritingRules.Mode.REWRITE?background:card,24,0);
        replyTab.setAlpha(mode==AiWritingRules.Mode.REPLY?1f:.5f);rewriteTab.setAlpha(mode==AiWritingRules.Mode.REWRITE?1f:.5f);
        boolean rewrite=mode==AiWritingRules.Mode.REWRITE;
        style.setVisibility(VISIBLE);
        style.setText(choice.label());
        style.setContentDescription("当前风格："+choice.label()+"，点击更换");
        Drawable arrow=AiReplyComponents.hostDrawable(panel,"c_ct_down_arrow_day");
        if(arrow!=null){arrow.setTint(accent);arrow.setBounds(0,0,dp(12),dp(12));style.setCompoundDrawables(null,null,arrow,null);style.setCompoundDrawablePadding(dp(5));}
        rewriteActions.setVisibility(rewrite?VISIBLE:GONE);
        // Both modes show results in the same place; the style picker is a separate sheet now.
        scroller.removeAllViews();
        scroller.addView(results,new ScrollView.LayoutParams(-1,-2));
    }
    private TextView side(String label,Runnable action){TextView view=text(label,13);view.setTextColor(accent);surface(view,card,8,0);view.setOnClickListener(v->action.run());interactive.add(view);return view;}
    private TextView icon(String label,String name,Runnable action){TextView view=text("",12);decorateIcon(view,label,name);view.setOnClickListener(v->action.run());interactive.add(view);return view;}
    private void decorateIcon(TextView view,String label,String name){
        view.setText("");panel.appearance.apply(view,UiAppearance.Role.CONTENT);view.setPadding(dp(8),dp(10),dp(8),dp(10));
        view.setGravity(Gravity.CENTER);view.setMinWidth(0);view.setContentDescription(label);
        Drawable icon=AiReplyComponents.hostDrawable(panel,name);
        if(icon!=null){icon.setBounds(0,0,dp(24),dp(24));view.setCompoundDrawables(icon,null,null,null);}else view.setText(label);
    }
    private TextView text(String value,int size){TextView view=SettingsUi.label(getContext(),value,size,panel.foreground);view.setGravity(Gravity.CENTER);view.setPadding(0,0,0,0);view.setFocusable(true);return view;}
    private void surface(View view,int color,int radius,int stroke){panel.appearance.hostBoardSurface(view,color,radius,stroke);}
    private int dp(int value){return SettingsUi.dp(getContext(),value);}
}
