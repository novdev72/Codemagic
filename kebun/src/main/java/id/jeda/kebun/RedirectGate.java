package id.jeda.kebun;

/** Only act on a fresh scan. A missed transition back to Home must never disable later redirects. */
final class RedirectGate {
    static final long SETTLE_MS=1200;
    private Feed lastFeed;
    private Feed.Action lastAction;
    private long lastAttempt;
    private boolean sameViewer;

    Feed.Action next(Feed feed, Feed.Action candidate, boolean viewer, long now) {
        if(candidate==Feed.Action.NONE || feed!=lastFeed)return candidate;
        if(now-lastAttempt<SETTLE_MS)return Feed.Action.NONE;
        if(viewer && sameViewer && lastAction==Feed.Action.TARGET && candidate==Feed.Action.TARGET)
            return Feed.Action.BACK;
        return candidate;
    }
    void attempted(Feed feed, Feed.Action action, long now) {
        lastFeed=feed;
        lastAction=action;
        lastAttempt=now;
        sameViewer=true;
    }
    void leftViewer(){sameViewer=false;}
    void clear(){lastFeed=null;leftViewer();}
}
