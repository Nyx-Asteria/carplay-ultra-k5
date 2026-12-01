package ioniq6.cpclimate;
public final class BoseCenterpointTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        BoseCenterpoint.Sample s=new BoseCenterpoint.Sample(1,100,4,41,1,1);
        check(s.current(1,4,41,101)&&s.current(1,4,41,10100),"valid snapshot");
        check(!s.current(2,4,41,101)&&!s.current(1,2,41,101)&&!s.current(1,4,38,101),"session and source scope");
        check(!s.current(1,4,41,10101)&&!s.current(1,4,41,99),"freshness");
        check("Available / state 1".equals(s.label()),"raw state only");
        check("Unavailable".equals(new BoseCenterpoint.Sample(1,100,4,41,0,-1).label()),"not available");
        check(VehiclePage.NONE.equals(new BoseCenterpoint.Sample(1,100,4,41,1,-1).label()),"unknown setting not off");
        check(VehiclePage.NONE.equals(new BoseCenterpoint.Sample(1,100,4,41,2,1).label()),"unknown availability");
        System.out.println("BoseCenterpointTest passed");
    }
}
