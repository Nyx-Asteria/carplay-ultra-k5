package ioniq6.cpclimate;
public final class LaneTrafficTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        LaneTraffic t=new LaneTraffic();
        check(t.summary(10).equals("rx_bytes=0 tx_bytes=0 rx_messages=0 tx_messages=0 rx_age_ms=-1 tx_age_ms=-1"),"no observed traffic");
        t.receivedBytes(25,100);t.receivedBytes(15,120);t.receivedMessage();
        t.sent(60,125);t.sent(20,130);t.receivedBytes(0,140);
        check(t.summary(150).equals("rx_bytes=40 tx_bytes=80 rx_messages=1 tx_messages=2 rx_age_ms=30 tx_age_ms=20"),"counts and ages");
        check(t.summary(110).endsWith("rx_age_ms=-1 tx_age_ms=-1"),"clock discontinuity");
        check(new LaneTraffic().summary(150).contains("rx_messages=0"),"new connection starts clean");
        System.out.println("LaneTrafficTest passed");
    }
}
