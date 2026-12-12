package id.jeda.kebun;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.SharedPreferences;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import android.graphics.Rect;
import android.os.*;
import android.view.accessibility.*;
import java.util.Locale;
import java.util.regex.Pattern;

public final class GardenService extends AccessibilityService {
    private static final Pattern POST_ID=Pattern.compile("(feed|timeline|post|video)_(item|card|row|post)");
    private GardenState state;
    private AwaySchedule away;
    private Set<String> protectedApps;
    private long nextHomeAttempt;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed=(prefs,key)->{
        if(key==null || key.startsWith(AwaySchedule.PREFIX))watchSelectedApps();
    };
    private void watchSelectedApps(){
        AccessibilityServiceInfo info=getServiceInfo();
        protectedApps=PhoneApps.protectedPackages(this);
        if(info==null)return;
        Set<String> packages=new HashSet<>();
        for(Feed feed:Feed.values())packages.addAll(Arrays.asList(feed.packages));
        if(away.enabled())packages.addAll(away.apps());
        info.packageNames=packages.toArray(new String[0]);
        setServiceInfo(info);
    }
    private void sendHome(){
        long now=SystemClock.elapsedRealtime();
        if(now<nextHomeAttempt)return;
        nextHomeAttempt=now+450;
        performGlobalAction(GLOBAL_ACTION_HOME);
    }
    private boolean blocked(CharSequence pkg,int minute){
        if(pkg==null)return false;
        String name=pkg.toString();
        return away.blocks(name,minute) && !protectedApps.contains(name);
    }
    private final Handler handler=new Handler(Looper.getMainLooper());
    private Feed lastFeed, pending;
    private final RedirectGate gate=new RedirectGate();
    private long shortTapUntil;
    private Feed shortTapFeed;
    private boolean tappedViewer;
    private long lastTick, pendingUntil, bufferedMs;
    private String usageDay;
    private int visited;
    private final Runnable pulse=new Runnable(){public void run(){ inspect(); handler.postDelayed(this,550); }};
    private boolean eventQueued;
    private final Runnable eventCheck=()->{eventQueued=false;inspect();};
    @Override protected void onServiceConnected(){state=new GardenState(this);away=new AwaySchedule(state.p);watchSelectedApps();state.p.registerOnSharedPreferenceChangeListener(changed);handler.removeCallbacks(pulse);handler.post(pulse);}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(away!=null && event.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                && blocked(event.getPackageName(),AwaySchedule.now())
                && getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked()){
            AccessibilityNodeInfo window=getRootInActiveWindow();
            try{
                if(window==null || blocked(window.getPackageName(),AwaySchedule.now()))sendHome();
            }finally{if(window!=null)window.recycle();}
        }
        if(event.getEventType()==AccessibilityEvent.TYPE_VIEW_CLICKED){
            Feed feed=Feed.forPackage(event.getPackageName());
            if(state!=null && feed!=null && state.active() && state.selected(feed)){
                AccessibilityNodeInfo clicked=event.getSource();
                if(clicked!=null)try{
                    if(shortEntry(feed,clicked)){
                        shortTapFeed=feed;
                        shortTapUntil=SystemClock.elapsedRealtime()+2500;
                    }
                } finally {clicked.recycle();}
            }
        }
        if(!eventQueued){eventQueued=true;handler.postDelayed(eventCheck,90);}
    }
    private static boolean shortEntry(Feed feed, AccessibilityNodeInfo clicked){
        AccessibilityNodeInfo node=AccessibilityNodeInfo.obtain(clicked);
        for(int depth=0;node!=null && depth<4;depth++){
            AccessibilityNodeInfo parent=null;
            try{
                if(feed.shortLabel(Feed.label(node.getContentDescription())) || feed.shortCard(viewId(node)))return true;
                if(depth<3)parent=node.getParent();
            } finally {node.recycle();}
            node=parent;
        }
        return false;
    }
    @Override public void onInterrupt(){reset();}
    @Override public void onDestroy(){if(state!=null)state.p.unregisterOnSharedPreferenceChangeListener(changed);handler.removeCallbacksAndMessages(null);reset();super.onDestroy();}
    private void flushUsage(){
        if(lastFeed!=null && bufferedMs>0)state.addUsage(lastFeed,usageDay,bufferedMs);
        bufferedMs=0;
    }
    private void leaveFeed(){flushUsage();lastFeed=null;}
    private void reset(){leaveFeed();gate.clear();pending=null;shortTapFeed=null;tappedViewer=false;}
    private static final class Screen {
        boolean safe, regularPlayer, atTarget, source, player, header, fullVideo, sideActions, reelControl;
        int shareY=-1, commentsY=-1;
        AccessibilityNodeInfo destination, inlinePause, inlineScroll;
    }
    private void inspect(){
        if(state==null)return;
        try{
            int minute=AwaySchedule.now();
            boolean focus=state.active(), awayActive=away.active(minute);
            if((!focus && !awayActive) || !getSystemService(PowerManager.class).isInteractive() || getSystemService(KeyguardManager.class).isKeyguardLocked()){reset();return;}
            if(focus)state.markNight();
            AccessibilityNodeInfo root=getRootInActiveWindow();
            if(root==null){leaveFeed();return;}
            try {
                if(awayActive && blocked(root.getPackageName(),minute)){reset();sendHome();return;}
                if(!focus){reset();return;}
                Feed feed=Feed.forPackage(root.getPackageName());
                if(feed==null || !state.selected(feed)){reset();return;}
                Rect screen=new Rect(); root.getBoundsInScreen(screen);
                Screen found=new Screen();
                try{
                    visited=0; scan(feed,root,null,false,screen,found,0,null,null);
                    long now=SystemClock.elapsedRealtime();
                    if(pending!=feed || now>pendingUntil) pending=null;
                    boolean tapped=feed==shortTapFeed && (now<=shortTapUntil || tappedViewer);
                    boolean verticalRail=found.shareY>=0 && found.commentsY>=0
                            && Math.abs(found.shareY-found.commentsY)>screen.height()*.035;
                    boolean viewer=feed.viewer(found.player,found.header,tapped,found.fullVideo,found.sideActions)
                            || feed.semanticViewer(found.header,tapped,found.fullVideo,verticalRail,found.reelControl);
                    // A normal watch container may remain behind YouTube's dedicated Shorts player.
                    found.safe=feed.protectsPlayback(found.safe,found.regularPlayer,found.player);
                    tappedViewer=tapped && viewer && !found.safe;
                    if(feed!=shortTapFeed || found.safe || !tappedViewer && now>shortTapUntil)shortTapFeed=null;
                    boolean playingInline=found.inlinePause!=null || found.inlineScroll!=null;
                    if(found.atTarget && !viewer && !playingInline && pending==feed){state.redirected();pending=null;}
                    boolean source=!found.safe && (viewer || playingInline || found.source && !found.atTarget);
                    if(!source){
                        leaveFeed();
                        gate.leftViewer();
                        return;
                    }
                    String today=GardenState.date();
                    if(lastFeed!=feed || !today.equals(usageDay))leaveFeed();
                    if(lastFeed==feed)bufferedMs+=Math.max(0,Math.min(1000,now-lastTick));
                    lastTick=now;lastFeed=feed;usageDay=today;
                    if(bufferedMs>=4000)flushUsage();
                    if(state.reduce() && state.usage(feed,today)+bufferedMs<state.budget()*60000L)return;
                    Feed.Action action=feed.action(found.safe,found.atTarget,found.source,viewer,
                            found.destination!=null,found.inlinePause!=null,found.inlineScroll!=null);
                    action=gate.next(feed,action,viewer,now);
                    if(action==Feed.Action.NONE)return;
                    boolean success;
                    switch(action){
                        case TARGET: success=found.destination.performAction(AccessibilityNodeInfo.ACTION_CLICK);break;
                        case PAUSE: success=found.inlinePause.performAction(AccessibilityNodeInfo.ACTION_CLICK);break;
                        case SKIP_CARD: success=found.inlineScroll.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD);break;
                        case BACK: success=performGlobalAction(GLOBAL_ACTION_BACK);break;
                        default: return;
                    }
                    gate.attempted(feed,action,now);
                    if(success){
                        if(action==Feed.Action.BACK || action==Feed.Action.TARGET){pending=feed;pendingUntil=now+3000;}
                    }
                } finally {
                    if(found.destination!=null)found.destination.recycle();
                    if(found.inlinePause!=null)found.inlinePause.recycle();
                    if(found.inlineScroll!=null)found.inlineScroll.recycle();
                }
            } finally {root.recycle();}
        } catch(RuntimeException e){reset();}
    }
    private static final class Card {
        boolean marked, playing;
        AccessibilityNodeInfo pause;
    }

    private static String viewId(AccessibilityNodeInfo node){
        String raw=node.getViewIdResourceName();
        return raw==null?"":raw.substring(raw.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
    }
    private void scan(Feed feed,AccessibilityNodeInfo node,AccessibilityNodeInfo parentControl,boolean selectedParent,Rect bounds,Screen s,int depth,Card inheritedCard,AccessibilityNodeInfo scrollParent){
        if(++visited>900 || depth>40)return;
        if(!node.isVisibleToUser() && node.getChildCount()==0)return;
        Rect box=new Rect();
        node.getBoundsInScreen(box);
        if(!node.isVisibleToUser() || box.isEmpty()){
            for(int i=0;i<node.getChildCount() && visited<900;i++){
                AccessibilityNodeInfo child=node.getChild(i);
                if(child!=null)try{scan(feed,child,parentControl,selectedParent,bounds,s,depth+1,inheritedCard,scrollParent);}
                finally{child.recycle();}
            }
            return;
        }
        if(!Rect.intersects(bounds,box))return;
        String id=viewId(node);
        s.safe |= feed.safeId(id);
        s.regularPlayer |= feed.regularPlayer(id);
        boolean large=box.width()>=bounds.width()*.70 && box.height()>=bounds.height()*.50;
        s.player |= large && feed.player(id);
        CharSequence cls=node.getClassName();
        s.fullVideo |= inheritedCard==null && box.height()>=bounds.height()*.70 && large && (id.contains("video_player") || id.contains("player_view")
                || "android.view.SurfaceView".contentEquals(cls==null?"":cls)
                || "android.view.TextureView".contentEquals(cls==null?"":cls));
        boolean shortCard=feed.shortCard(id);
        boolean cardRoot=inheritedCard==null && (shortCard || POST_ID.matcher(id).matches()
                || id.equals("row_feed_media_parent") || id.equals("rich_item") || node.getCollectionItemInfo()!=null
                && box.width()>=bounds.width()*.65 && box.height()>bounds.height()*.18 && box.height()<bounds.height()*.90);
        // A playback control and the short-form marker must belong to the same post.
        Card card=cardRoot ? new Card() : inheritedCard;
        if(card!=null && shortCard)card.marked=true;
        AccessibilityNodeInfo control=node.isClickable()?node:parentControl;
        boolean selected=node.isSelected() || node.isCheckable() && node.isChecked() || selectedParent;
        boolean edge=box.centerY()<bounds.top+bounds.height()*.22 || box.centerY()>bounds.top+bounds.height()*.77;
        boolean tabId=id.contains("tab") || id.contains("navigation");
        boolean compact=box.height()<bounds.height()*.16 && box.width()<bounds.width()*.80;
        String desc=Feed.label(node.getContentDescription());
        boolean heading=(Build.VERSION.SDK_INT>=28 && node.isHeading()) || id.endsWith("_title") || id.endsWith("_header");
        String headingLabel=heading && desc.isEmpty()?Feed.label(node.getText()):desc;
        boolean top=box.centerY()<bounds.top+bounds.height()*.23;
        boolean titleNode=heading || control==null && "android.widget.TextView".contentEquals(cls==null?"":cls);
        if(card==null && top && compact && !tabId && titleNode && !node.isEditable()){
            String title=desc.isEmpty()?Feed.label(node.getText()):desc;
            s.header |= feed.shortLabel(title);
        }
        if(compact && box.centerX()>bounds.left+bounds.width()*.72 && box.centerY()>bounds.top+bounds.height()*.32
                && box.centerY()<bounds.bottom-bounds.height()*.09){
            if(feed.railShare(desc))s.shareY=box.centerY();
            if(feed.railComments(desc))s.commentsY=box.centerY();
            s.reelControl |= feed.reelControl(desc);
            s.sideActions |= card==null && (feed.railShare(desc) || feed.railComments(desc));
        }
        if(card!=null && !tabId){
            card.playing |= desc.equals("video playing") || desc.equals("video sedang diputar")
                    || desc.equals("pause video") || desc.equals("jeda video");
            card.marked |= feed.shortLabel(desc) || heading && feed.shortLabel(headingLabel);
            if(card.pause==null && control!=null && control.isEnabled() && compact
                    && (desc.equals("pause") || desc.equals("pause video") || desc.equals("jeda")
                    || desc.equals("jeda video") || desc.equals("jeda pemutaran"))){
                card.pause=AccessibilityNodeInfo.obtain(control);
            }
        }
        if(control!=null && compact && (edge || tabId)){
            String label=Feed.label(node.getContentDescription());
            if(label.isEmpty() && (tabId || feed.following() && edge) && !node.isEditable() && !node.isPassword()) {
                // Limit text matching to small labeled tab controls; do not inspect message bodies.
                if(tabId || isTabContainer(control))label=Feed.label(node.getText());
            }
            boolean dest=feed.targetLabel(label) || feed.destinationId(id);
            if(selected){
                s.atTarget |= dest; s.source |= feed.sourceLabel(label);
                s.safe |= label.matches("inbox|kotak masuk|direct|messages|pesan|chat|search|cari|profil|profile|subscriptions|langganan");
            }
            if(dest && s.destination==null && !selected && control.isEnabled())s.destination=AccessibilityNodeInfo.obtain(control);
        }
        AccessibilityNodeInfo nextControl=compact ? control : null;
        AccessibilityNodeInfo nextScroll=scrollParent;
        if(card==null && large && node.isScrollable() && node.getActionList().contains(
                AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD))nextScroll=node;
        for(int i=0;i<node.getChildCount() && visited<900;i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null)try{scan(feed,child,nextControl,compact && selected,bounds,s,depth+1,card,nextScroll);}finally{child.recycle();}
        }
        if(cardRoot && card.marked && card.playing && card.pause==null && scrollParent!=null && s.inlineScroll==null)
            s.inlineScroll=AccessibilityNodeInfo.obtain(scrollParent);
        if(cardRoot && card.pause!=null){
            if(card.marked && s.inlinePause==null)s.inlinePause=card.pause;
            else card.pause.recycle();
        }
    }
    private boolean isTabContainer(AccessibilityNodeInfo node){
        String id=node.getViewIdResourceName();CharSequence cls=node.getClassName();
        return id!=null && (id.contains("tab") || id.contains("navigation")) || cls!=null && cls.toString().contains("Tab");
    }
}
