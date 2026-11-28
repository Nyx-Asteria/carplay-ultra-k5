package ioniq6.cpclimate;
public final class SeatCommandTraceTest {
    static void has(String s,String part){if(s==null||!s.contains(part))throw new AssertionError(s+" missing "+part);}
    static void outcome(SeatCommandTrace.Observation o,String part,boolean sampleUsm,int side) {
        if(o==null)throw new AssertionError("missing observation");
        has(o.text,part);
        if(o.sampleUsm!=sampleUsm||o.command.side!=side)throw new AssertionError("incorrect follow-up policy: "+o.text);
    }
    public static void main(String[] args){
        if (!SeatCommandTrace.sessionMatches(1,1,true)
                || SeatCommandTrace.sessionMatches(1,2,true)
                || SeatCommandTrace.sessionMatches(1,1,false)) throw new AssertionError("session guard");
        SeatCommandTrace t=new SeatCommandTrace();
        has(t.accepted(0,7,8,1,100),"#1 driver");
        if(t.observe(0,8,1,200)!=null)throw new AssertionError("premature result");
        has(t.accepted(1,4,2,1,200),"#2 passenger");
        outcome(t.observe(0,7,1,400),"BCM matched",false,0);
        outcome(t.observe(1,2,1,3300),"unconfirmed",true,1);
        if(t.observe(1,2,1,3400)!=null)throw new AssertionError("duplicate timeout sample");
        has(t.accepted(0,5,5,1,4000),"#3");
        outcome(t.observe(0,5,1,4100),"already at requested state",false,0);
        t.accepted(0,6,5,1,5000);
        has(t.accepted(0,8,5,1,5100),"superseded");
        outcome(t.observe(0,8,2,5200),"session changed",false,0);
        t.accepted(1,7,-1,2,6000);
        outcome(t.observe(1,-1,2,9000),"unavailable",true,1);
        t.accepted(0,-1,-1,2,10000);
        if(t.observe(0,-1,2,10100)!=null)throw new AssertionError("invalid BCM sample matched");
        outcome(t.observe(0,-1,2,13000),"unavailable",true,0);
        System.out.println("SeatCommandTraceTest passed");
    }
}
