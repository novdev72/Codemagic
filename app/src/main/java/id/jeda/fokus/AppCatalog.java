package id.jeda.fokus;

import java.util.List;

public final class AppCatalog {
    public record SocialApp(String key, String name, String monogram, int color, List<String> packages, String detail) {}
    public static final List<SocialApp> APPS = List.of(
        new SocialApp("instagram", "Instagram", "IG", 0xffb83f7a, List.of("com.instagram.android"), "Beranda, Reels, Explore"),
        new SocialApp("youtube", "YouTube", "YT", 0xffdf4747, List.of("com.google.android.youtube"), "Beranda & Shorts"),
        new SocialApp("tiktok", "TikTok", "Tk", 0xff22263a, List.of("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), "For You & Following"),
        new SocialApp("facebook", "Facebook", "f", 0xff3576d4, List.of("com.facebook.katana"), "Beranda, Reels, Watch"),
        new SocialApp("x", "X / Twitter", "X", 0xff222222, List.of("com.twitter.android"), "Beranda & For You"),
        new SocialApp("reddit", "Reddit", "r", 0xffe46b37, List.of("com.reddit.frontpage"), "Home & Popular"),
        new SocialApp("threads", "Threads", "@", 0xff333333, List.of("com.instagram.barcelona"), "For You & Following"),
        new SocialApp("snapchat", "Snapchat", "S", 0xff9b8100, List.of("com.snapchat.android"), "Spotlight & Discover")
    );
    public static SocialApp find(String packageName) {
        for (SocialApp app : APPS) if (app.packages().contains(packageName)) return app;
        return null;
    }
    private AppCatalog() {}
}
