package ioniq6.cpclimate;

/** Observed VSP socket bytes and parsed/sent application messages only.
 * No payloads or synthetic traffic. Clock supplied by caller, monotonic. */
final class LaneTraffic {
    private long rxBytes,txBytes,rxMessages,txMessages,lastRx=-1,lastTx=-1;
    synchronized void receivedBytes(int n,long now){if(n>0){rxBytes+=n;lastRx=now;}}
    synchronized void receivedMessage(){rxMessages++;}
    synchronized void sent(int n,long now){if(n>0){txBytes+=n;txMessages++;lastTx=now;}}
    private static long age(long last,long now){return last<0||now<last?-1:now-last;}
    synchronized String summary(long now){
        return "rx_bytes="+rxBytes+" tx_bytes="+txBytes+" rx_messages="+rxMessages+" tx_messages="+txMessages
                +" rx_age_ms="+age(lastRx,now)+" tx_age_ms="+age(lastTx,now);
    }
}
