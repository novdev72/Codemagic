package id.jeda.kebun;

import org.junit.Test;
import static org.junit.Assert.*;
import static id.jeda.kebun.Feed.*;

public class GardenRulesTest {
    @Test public void instagramHomeAllowed(){assertFalse(INSTAGRAM.player("feed_timeline"));assertFalse(INSTAGRAM.sourceLabel("beranda"));assertTrue(INSTAGRAM.targetLabel("beranda"));}
    @Test public void instagramMessagesWin(){assertTrue(INSTAGRAM.safeId("direct_thread_messages_list"));assertEquals(Action.NONE,INSTAGRAM.action(true,false,true,true,true,false,false));}
    @Test public void instagramReelsDetected(){assertTrue(INSTAGRAM.player("clips_viewer_view_pager"));assertEquals(Action.TARGET,INSTAGRAM.action(false,false,false,true,true,false,false));}
    @Test public void followingNeverTriggers(){assertTrue(TIKTOK.targetLabel("following"));assertEquals(Action.NONE,TIKTOK.action(false,true,true,false,true,false,false));assertFalse(TIKTOK.player("feed_viewpager"));}
    @Test public void localizedTikTokTab(){assertTrue(TIKTOK.sourceLabel(Feed.label("Untuk Anda, tab 1 dari 3")));assertTrue(TIKTOK.targetLabel(Feed.label("Tab Mengikuti")));}
    @Test public void youtubeShortsOnly(){assertTrue(YOUTUBE.player("shorts_player"));assertFalse(YOUTUBE.player("watch_player"));assertFalse(YOUTUBE.sourceLabel("home"));}
    @Test public void unknownScreensPass(){for(Feed f:values())assertEquals(Action.NONE,f.action(false,false,false,false,false,false,false));}
    @Test public void otherPackagesUnchanged(){assertNull(forPackage("com.example.android"));assertNull(forPackage(null));}
    @Test public void relatedFeedsMapToTheirDestination(){assertTrue(THREADS.targetLabel("mengikuti"));assertTrue(X.targetLabel("following"));assertTrue(FACEBOOK.targetLabel("beranda"));}
    @Test public void viewerOverSelectedHomeCloses(){for(Feed f:values())assertEquals(Action.BACK,f.action(false,true,false,true,false,false,false));}
    @Test public void viewerWithHiddenTabsCloses(){for(Feed f:values())assertEquals(Action.BACK,f.action(false,false,false,true,false,false,false));}
    @Test public void activeShortInCardPauses(){for(Feed f:values())assertEquals(Action.PAUSE,f.action(false,true,false,false,false,true,false));}
    @Test public void regularCardAndPreviewPass(){for(Feed f:values())assertEquals(Action.NONE,f.action(false,true,false,false,false,false,false));}
    @Test public void protectedScreenWinsOverCard(){for(Feed f:values())assertEquals(Action.NONE,f.action(true,true,false,false,true,true,false));}
    @Test public void followingRoutesForYou(){for(Feed f:new Feed[]{TIKTOK,THREADS,X})assertEquals(Action.TARGET,f.action(false,false,true,false,true,true,false));}
    @Test public void noBackOnForYouWithoutTarget(){assertEquals(Action.NONE,TIKTOK.action(false,false,true,false,false,false,false));}
    @Test public void markedTapWithViewerControls(){assertTrue(FACEBOOK.viewer(false,false,true,true,true));}
    @Test public void regularFullscreenVideoPasses(){assertFalse(YOUTUBE.viewer(false,false,false,true,true));}
    @Test public void tapOrHeadingAloneCannotCloseHome(){assertFalse(INSTAGRAM.viewer(false,true,true,false,true));assertFalse(INSTAGRAM.viewer(false,true,true,true,false));}
    @Test public void knownInlineCardsAndLocalizedLabels(){assertTrue(INSTAGRAM.shortCard("clips_inline_player"));assertTrue(INSTAGRAM.shortLabel("reel dari seseorang"));assertFalse(INSTAGRAM.shortCard("feed_video_player"));}
    @Test public void playingShortWithoutPauseCanScrollPast(){assertEquals(Action.SKIP_CARD,INSTAGRAM.action(false,true,false,false,false,false,true));}
    @Test public void inlinePausePreferredOverScroll(){assertEquals(Action.PAUSE,FACEBOOK.action(false,true,false,false,false,true,true));}

    @Test public void repeatedOpensAfterBackEvenWhenHomeWasNeverSampled(){
        for(Feed f:new Feed[]{INSTAGRAM,YOUTUBE,FACEBOOK}){
            RedirectGate gate=new RedirectGate();
            for(int entry=0;entry<5;entry++){
                long now=entry*RedirectGate.SETTLE_MS;
                Action requested=f.action(false,true,false,true,false,false,false);
                assertEquals(Action.BACK,gate.next(f,requested,true,now));
                gate.attempted(f,Action.BACK,now);
                assertEquals(Action.NONE,gate.next(f,requested,true,now+100));
            }
        }
    }
    @Test public void homeDuringTransitionDoesNotReceiveSecondBack(){
        RedirectGate gate=new RedirectGate();
        gate.attempted(INSTAGRAM,Action.BACK,0);
        gate.leftViewer();
        Action home=INSTAGRAM.action(false,true,false,false,false,false,false);
        assertEquals(Action.NONE,gate.next(INSTAGRAM,home,false,2500));
        assertEquals(Action.BACK,gate.next(INSTAGRAM,Action.BACK,true,2510));
    }
    @Test public void targetClickThatDoesNotCloseViewerHasFallback(){
        RedirectGate gate=new RedirectGate();
        gate.attempted(YOUTUBE,Action.TARGET,100);
        assertEquals(Action.NONE,gate.next(YOUTUBE,Action.TARGET,true,300));
        assertEquals(Action.BACK,gate.next(YOUTUBE,Action.TARGET,true,1800));
        gate.leftViewer();
        assertEquals(Action.TARGET,gate.next(YOUTUBE,Action.TARGET,true,1900));
    }
    @Test public void movingBetweenAppsDoesNotCarryOverCooldown(){
        RedirectGate gate=new RedirectGate();
        gate.attempted(INSTAGRAM,Action.BACK,500);
        assertEquals(Action.BACK,gate.next(FACEBOOK,Action.BACK,true,800));
    }
    @Test public void youtubeFullscreenIdsExcludeFeedShelves(){
        for(String id:new String[]{"reel_recycler","reel_watch_player","reel_player_page_container","reel_player_overlay"})
            assertTrue(YOUTUBE.player(id));
        assertFalse(YOUTUBE.player("shorts_shelf"));
        assertFalse(YOUTUBE.player("watch_player"));
    }
    @Test public void shortsAboveNormalWatchContainerIsStillRecognized(){
        assertFalse(YOUTUBE.protectsPlayback(false,true,true));
        assertTrue(YOUTUBE.protectsPlayback(false,true,false));
        assertTrue(YOUTUBE.protectsPlayback(true,true,true));
    }
    @Test public void facebookSemanticViewerWithVirtualControls(){
        assertTrue(FACEBOOK.semanticViewer(true,false,false,true,false));
        assertTrue(FACEBOOK.semanticViewer(false,false,false,true,FACEBOOK.reelControl("bagikan reel ini")));
        assertTrue(FACEBOOK.railComments("14 komentar"));
        assertTrue(FACEBOOK.railShare("bagikan reel ini"));
    }
    @Test public void facebookShelfAndLongVideoDoNotMatchSemanticViewer(){
        assertFalse(FACEBOOK.semanticViewer(true,false,false,false,false));
        assertFalse(FACEBOOK.semanticViewer(false,false,true,true,false));
        assertFalse(FACEBOOK.semanticViewer(false,true,true,false,false));
    }
    @Test public void longAccessibilityLabelKeepsControlPrefix(){
        String label="Comments, "+new String(new char[150]).replace((char)0,'a');
        assertTrue(FACEBOOK.railComments(Feed.label(label)));
    }
}
