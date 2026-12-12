package id.jeda.kebun;

import java.util.Locale;
import java.util.regex.Pattern;

enum Feed {
    INSTAGRAM("Instagram", "Reels", "Beranda", "com.instagram.android"),
    TIKTOK("TikTok", "Untuk Anda", "Mengikuti", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically"),
    YOUTUBE("YouTube", "Shorts", "Beranda", "com.google.android.youtube"),
    FACEBOOK("Facebook", "Reels", "Beranda", "com.facebook.katana"),
    THREADS("Threads", "Untuk Anda", "Mengikuti", "com.instagram.barcelona"),
    X("X", "Untuk Anda", "Mengikuti", "com.twitter.android");
    private static final Pattern SHORT_CARD=Pattern.compile("(clips|reel|reels|shorts)_(feed_card|card|inline_player|video_card)");
    final String app, source, target;
    final String[] packages;
    Feed(String app,String source,String target,String... packages) {
        this.app=app; this.source=source; this.target=target; this.packages=packages;
    }
    static Feed forPackage(CharSequence pkg) {
        if (pkg != null) for (Feed f : values()) for (String p : f.packages) if (p.contentEquals(pkg)) return f;
        return null;
    }
    boolean following() { return this==TIKTOK || this==THREADS || this==X; }
    boolean sourceLabel(String label) {
        if (following()) return label.equals("for you") || label.equals("untuk anda") || label.equals("saran");
        return source.toLowerCase(Locale.ROOT).equals(label);
    }
    boolean targetLabel(String label) {
        return following() ? label.equals("following") || label.equals("mengikuti") : label.equals("home") || label.equals("beranda");
    }
    boolean player(String id) {
        switch(this) {
            case INSTAGRAM: return id.equals("clips_viewer_view_pager") || id.equals("clips_view_pager") || id.equals("clips_viewer_root");
            case YOUTUBE: return id.equals("reel_recycler") || id.equals("reel_watch_player") || id.equals("reel_player")
                    || id.startsWith("reel_player_") || id.equals("reel_watch_fragment") || id.equals("reels_view_pager") || id.equals("shorts_player") || id.equals("shorts_surface");
            case FACEBOOK: return id.equals("reels_viewer") || id.equals("reels_viewer_pager") || id.equals("reels_viewer_root") || id.equals("reels_viewer_container");
            default: return false;
        }
    }
    boolean safeId(String id) {
        return id.equals("direct_thread_messages_list") || id.equals("direct_inbox_recycler_view") ||
            id.equals("row_thread_composer_edittext") || id.equals("chat_input") || id.equals("message_list") ||
            id.equals("search_results") || id.equals("profile_header");
    }
    boolean destinationId(String id) {
        return this==INSTAGRAM && id.equals("feed_tab") || following() && id.equals("following_tab");
    }
    static String label(CharSequence description) {
        if (description==null) return "";
        return description.subSequence(0,Math.min(description.length(),120)).toString().split(",",2)[0].trim().toLowerCase(Locale.ROOT).replaceFirst("^(tab|tabulasi) ","").replaceFirst(" (tab|tabulasi)$","");
    }
    boolean shortLabel(String label) {
        return label.equals("reel") || label.equals("reels") || label.equals("shorts")
            || label.startsWith("reel by ") || label.startsWith("reels by ")
            || label.startsWith("reel dari ") || label.startsWith("reels dari ")
            || label.equals("watch reel") || label.equals("watch reels") || label.equals("watch shorts")
            || label.equals("tonton reel") || label.equals("tonton reels") || label.equals("tonton shorts");
    }
    boolean protectsPlayback(boolean protectedScreen, boolean regularPlayer, boolean dedicatedShortPlayer) {
        return protectedScreen || regularPlayer && !dedicatedShortPlayer;
    }

    boolean regularPlayer(String id) {
        return id.equals("watch_panel") || id.equals("watch_player");
    }

    boolean railShare(String label) {
        return label.equals("share") || label.startsWith("share ") || label.equals("bagikan") || label.startsWith("bagikan ");
    }

    boolean railComments(String label) {
        return label.equals("comment") || label.equals("comment on this reel") || label.equals("comments") || label.startsWith("comments ") || label.startsWith("view comments")
                || label.equals("beri komentar") || label.equals("komentari reel ini") || label.equals("komentar") || label.startsWith("komentar ") || label.startsWith("lihat komentar")
                || label.matches("[0-9][0-9., ]*[kmb]? (comments|komentar)");
    }

    boolean reelControl(String label) {
        return this==FACEBOOK && (label.equals("share reel") || label.equals("share this reel")
                || label.equals("bagikan reel") || label.equals("bagikan reel ini")
                || label.equals("more options for this reel") || label.equals("opsi lainnya untuk reel ini"));
    }

    boolean semanticViewer(boolean title, boolean recentTap, boolean video, boolean verticalRail, boolean explicitControl) {
        if(following())return false;
        return verticalRail && (explicitControl || (title || recentTap) && (video || this==FACEBOOK));
    }

    boolean shortCard(String id) {
        return SHORT_CARD.matcher(id).matches();
    }

    boolean viewer(boolean dedicated, boolean titled, boolean openedShort, boolean fullVideo, boolean sideActions) {
        return dedicated || (titled || openedShort) && fullVideo && sideActions;
    }

    enum Action { NONE, TARGET, BACK, PAUSE, SKIP_CARD }

    Action action(boolean safe, boolean atTarget, boolean sourceSelected, boolean viewer,
                  boolean targetAvailable, boolean canPause, boolean canSkip) {
        if (safe) return Action.NONE;
        if (viewer) return !atTarget && targetAvailable ? Action.TARGET : Action.BACK;
        if (sourceSelected && !atTarget && targetAvailable) return Action.TARGET;
        if (canPause) return Action.PAUSE;
        if (canSkip) return Action.SKIP_CARD;
        return Action.NONE;
    }
}
