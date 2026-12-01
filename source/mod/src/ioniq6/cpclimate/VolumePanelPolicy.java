package ioniq6.cpclimate;
final class VolumePanelPolicy {
    static final long LEASE_MS = 2500L;
    /** Reject delayed grants after revocation. Equal-time revocation wins.
     * Receiver lifetime is the system_server process; monotonic clock is boot-wide. */
    static final class Lease {
        private long latest=-1,until;
        private boolean granted;
        synchronized void receive(long now,long issued,boolean ready){
            if(!fresh(now,issued))return;
            if(issued<latest || (issued==latest&&!granted&&ready))return;
            latest=issued;granted=ready;until=ready?issued+LEASE_MS:0;
        }
        synchronized long until(){return until;}
    }
    static boolean fresh(long now, long issued) {
        return issued >= 0 && now >= issued && now - issued < LEASE_MS;
    }
    static boolean eligible(boolean enabled, boolean verifiedBackend, boolean setting, long until, long now) {
        return enabled && verifiedBackend && setting && now >= 0 && until > now && until - now <= LEASE_MS;
    }
    static boolean suppress(boolean enabled, boolean verifiedBackend, boolean setting, long until, long now,
                            boolean connected, boolean foreground) {
        return eligible(enabled, verifiedBackend, setting, until, now) && connected && foreground;
    }
}
