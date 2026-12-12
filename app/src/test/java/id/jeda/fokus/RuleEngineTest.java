package id.jeda.fokus;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;
import static id.jeda.fokus.RuleEngine.Decision.*;

public class RuleEngineTest {
    private RuleEngine.Element id(String name) { return new RuleEngine.Element("com.instagram.android:id/" + name, false, false, ""); }
    private RuleEngine.Element nav(String label) { return new RuleEngine.Element("nav_tab", true, false, label); }
    private RuleEngine.Element scrolling() { return new RuleEngine.Element("recycler", false, true, ""); }
    private RuleEngine.Decision eval(String pkg, RuleEngine.Element... elements) { return RuleEngine.evaluate(new RuleEngine.Snapshot(pkg, List.of(elements)), false); }
    @Test public void instagramFeedBlocks() { assertEquals(BLOCK_FEED, eval("com.instagram.android", id("feed_timeline"))); }
    @Test public void messagesWinOverRetainedFeed() { assertEquals(ALLOW, eval("com.instagram.android", id("feed_timeline"), id("direct_thread_messages_list"))); }
    @Test public void selectedInboxWinsOverBackgroundFeed() { assertEquals(ALLOW, eval("com.instagram.android", id("feed_timeline"), nav("Inbox"))); }
    @Test public void scrollAloneIsNeverBlocked() { assertEquals(UNKNOWN, eval("com.instagram.android", scrolling())); }
    @Test public void ordinaryUnselectedLabelDoesNotBlock() { assertEquals(UNKNOWN, eval("com.instagram.android", new RuleEngine.Element("label", false, true, "Home"))); }
    @Test public void selectedHomeWithScrollBlocks() { assertEquals(BLOCK_FEED, eval("com.zhiliaoapp.musically", nav("Home"), scrolling())); }
    @Test public void localizedHomeWithScrollBlocks() { assertEquals(BLOCK_FEED, eval("com.facebook.katana", nav("Beranda"), scrolling())); }
    @Test public void youtubeSearchAllowed() { assertEquals(ALLOW, eval("com.google.android.youtube", id("search_results"), scrolling())); }
    @Test public void shortsBlocks() { assertEquals(BLOCK_FEED, eval("com.google.android.youtube", id("reel_watch_fragment"))); }
    @Test public void unknownAppUnaffected() { assertEquals(ALLOW, RuleEngine.evaluate(new RuleEngine.Snapshot("com.bank.app", List.of(id("feed_timeline"))), true)); }
    @Test public void strictBlocksEvenMessages() { assertEquals(BLOCK_APP, RuleEngine.evaluate(new RuleEngine.Snapshot("com.instagram.android", List.of(id("direct_thread_messages_list"))), true)); }
    @Test public void noGenericSubstringMatching() { assertEquals(UNKNOWN, eval("com.instagram.android", id("message_feed_timeline_label"))); }
    @Test public void unknownNewUiFailsOpen() { assertEquals(UNKNOWN, eval("com.instagram.android", id("new_unrecognized_reel"))); }
    @Test public void everyCatalogAppHasHomeRules() {
        for (var app : AppCatalog.APPS) {
            String label = app.key().equals("snapchat") ? "Spotlight" : "Home";
            assertEquals(app.name(), BLOCK_FEED, eval(app.packages().get(0), nav(label), scrolling()));
        }
    }
}
