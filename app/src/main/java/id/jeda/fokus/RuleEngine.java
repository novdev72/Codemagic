package id.jeda.fokus;

import java.util.*;

/** Pure, deterministic rules. Unknown screens are allowed; no speculative block. */
public final class RuleEngine {
    public enum Decision { ALLOW, UNKNOWN, BLOCK_FEED, BLOCK_APP }
    public record Element(String id, boolean selected, boolean scrollable, String selectedNavigationLabel) {}
    public record Snapshot(String packageName, List<Element> elements) {}
    private record Rules(Set<String> feeds, Set<String> safe, Set<String> blockedLabels, Set<String> safeLabels) {}
    private static Set<String> set(String... values) { return Set.of(values); }
    private static final Set<String> SAFE_NAV = set("inbox", "kotak masuk", "messages", "pesan", "chat", "chats", "profile", "profil", "search", "cari", "subscriptions", "subscription", "langganan", "notifications", "notifikasi", "camera", "kamera");
    private static final Map<String, Rules> RULES = Map.ofEntries(
        Map.entry("instagram", new Rules(set("feed_timeline", "main_feed", "clips_viewer_view_pager", "clips_view_pager", "explore_grid"), set("direct_inbox_recycler_view", "direct_thread_messages_list", "row_thread_composer_edittext", "direct_thread_list", "profile_header"), set("home", "beranda", "reels", "explore", "jelajahi"), SAFE_NAV)),
        Map.entry("youtube", new Rules(set("reel_watch_fragment", "reels_view_pager", "shorts_player", "shorts_surface"), set("watch_panel", "watch_player", "search_results", "search_query", "player_view"), set("home", "beranda", "shorts"), SAFE_NAV)),
        Map.entry("tiktok", new Rules(set("feed_view_pager", "feed_viewpager"), set("chat_list", "message_list", "chat_input"), set("home", "beranda", "for you", "untuk anda", "following", "mengikuti"), SAFE_NAV)),
        Map.entry("facebook", new Rules(set("news_feed", "reels_viewer", "watch_feed"), set("inbox_recycler_view", "thread_view", "composer_edit_text"), set("home", "beranda", "reels", "watch", "video"), SAFE_NAV)),
        Map.entry("x", new Rules(set("timeline", "home_timeline"), set("dm_conversation", "dm_inbox", "dm_composer"), set("home", "beranda", "for you", "untuk anda", "following", "mengikuti"), SAFE_NAV)),
        Map.entry("reddit", new Rules(set("frontpage_listing", "home_feed"), set("chat_recycler_view", "chat_message_input"), set("home", "beranda", "popular", "populer", "watch"), SAFE_NAV)),
        Map.entry("threads", new Rules(set("feed_recycler_view", "home_feed"), set("inbox_list", "message_list", "profile_header"), set("home", "beranda", "for you", "untuk anda", "following", "mengikuti"), SAFE_NAV)),
        Map.entry("snapchat", new Rules(set("spotlight_view_pager", "discover_feed"), set("chat_message_list", "chat_input"), set("spotlight", "discover", "temukan"), SAFE_NAV))
    );
    public static Decision evaluate(Snapshot screen, boolean strict) {
        AppCatalog.SocialApp app = AppCatalog.find(screen.packageName());
        if (app == null) return Decision.ALLOW;
        if (strict) return Decision.BLOCK_APP;
        Rules rules = RULES.get(app.key());
        boolean blockedNav = false, scrolling = false, strongFeed = false;
        for (Element e : screen.elements()) {
            String id = suffix(e.id());
            // Safe evidence wins even if an offscreen feed is retained in the tree.
            if (rules.safe.contains(id)) return Decision.ALLOW;
            String label = normalize(e.selectedNavigationLabel());
            if (e.selected && rules.safeLabels.contains(label)) return Decision.ALLOW;
            if (e.selected && rules.blockedLabels.contains(label)) blockedNav = true;
            if (e.selected && rules.safe.contains(id)) return Decision.ALLOW;
            if (rules.feeds.contains(id)) strongFeed = true;
            scrolling |= e.scrollable;
        }
        if (strongFeed || (blockedNav && scrolling)) return Decision.BLOCK_FEED;
        return Decision.UNKNOWN;
    }
    static String suffix(String id) {
        if (id == null) return "";
        int slash = id.lastIndexOf('/');
        return slash >= 0 ? id.substring(slash + 1) : id;
    }
    static String normalize(String value) { return value == null ? "" : value.trim().toLowerCase(Locale.ROOT); }
    private RuleEngine() {}
}
