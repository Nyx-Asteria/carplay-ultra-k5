package ioniq6.cpclimate;

/** Reader-local timestamp window. Never replay unbounded logcat backlog. */
final class ProjectionCaptureWindow {
    static final long INITIAL_OVERLAP_MS=1000, RETRY_REPLAY_MS=10000;
    private boolean begun;
    private long epochFloor, floor, lastStart, latest=Long.MIN_VALUE;

    /** Return true on restart, including a detected wall-clock reset. */
    boolean begin(long now) {
        boolean retry=begun;
        if(!begun || now<lastStart || (latest!=Long.MIN_VALUE && latest>now+INITIAL_OVERLAP_MS)) {
            epochFloor=now-INITIAL_OVERLAP_MS;
            latest=Long.MIN_VALUE;
        }
        floor=Math.max(epochFloor,now-(retry?RETRY_REPLAY_MS:INITIAL_OVERLAP_MS));
        // Strictly beyond previous high-water mark on replay. Multiple messages
        // sharing a timestamp remain admissible within the same reader run.
        if(latest!=Long.MIN_VALUE)floor=Math.max(floor,latest+1);
        lastStart=now;
        begun=true;
        return retry;
    }
    boolean accept(long at,long now) {
        if(!begun || at<floor || at>now+INITIAL_OVERLAP_MS)return false;
        latest=Math.max(latest,at);
        return true;
    }
}
