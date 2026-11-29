package ioniq6.cpclimate;
public final class PreSessionEventsTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        PreSessionEvents q=new PreSessionEvents();
        q.add("old",1000,2000,0);
        q.add("previous",10000,12000,0);
        q.add("recent",12500,12500,0);
        q.add("future",20000,12500,0);
        java.util.List<PreSessionEvents.Event> r=q.drain(13000,11000);
        check(r.size()==1 && r.get(0).at==12500 && r.get(0).message.equals("recent"));
        check(q.drain(13000,0).isEmpty());
        q.add("expires",15000,15000,0);
        check(q.drain(15000+PreSessionEvents.MAX_AGE_MS+1,0).isEmpty());
        for(int i=0;i<PreSessionEvents.LIMIT+8;i++)q.add("event"+i,30000+i,31000,0);
        r=q.drain(31000,0);
        check(r.size()==PreSessionEvents.LIMIT && r.get(0).message.equals("event8"));
        q.add("password=example",40000,40000,0);
        check(q.drain(40000,0).get(0).message.equals("[sensitive message withheld]"));
        q.add("early negotiation",50000,50000,0);
        check(q.drain(110000,0).size()==1);
        q.add("startup",120000,120000,0);
        check(q.snapshot(120001,0).size()==1);
        check(q.snapshot(120001,0).size()==1);
        check(q.drain(120001,0).size()==1);
        check(q.snapshot(120001,0).isEmpty());
        q.add("first failure",130000,130000,0);
        q.add("[theme] negotiation snapshot unavailable",130001,130001,0);
        check(q.checkpoint(130002,0).size()==2);
        check(q.checkpoint(130003,0).isEmpty());
        q.add("[theme] negotiation snapshot unavailable",140000,140000,0);
        check(q.checkpoint(140001,0).isEmpty());
        // A later reconnect failure, even after a previous established session.
        q.add("later failure",150000,150000,0);
        check(q.checkpoint(150001,145000).size()==1);
        check(q.drain(150001,145000).size()==1);
        q.add("post-session failure",160000,160000,0);
        check(q.checkpoint(160001,155000).size()==1);
        check(q.drain(160002,155000).size()==1);
        // Delayed arrival with an older timestamp must still be a new event.
        q.add("late native evidence",159999,160003,0);
        check(q.checkpoint(160003,155000).size()==1);
        System.out.println("PreSessionEventsTest passed");
    }
}
