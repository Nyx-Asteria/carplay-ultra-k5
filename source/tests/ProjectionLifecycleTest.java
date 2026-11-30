package ioniq6.cpclimate;
public final class ProjectionLifecycleTest{
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        ProjectionLifecycle l=new ProjectionLifecycle();
        Object first=new Object(),next=new Object();
        check(!l.end(first)&&!l.start(null),"no active owner");
        check(l.start(first)&&l.owns(first),"initial owner");
        check(l.start(first)&&l.owns(first),"same-object start retained, not guessed duplicate");
        check(l.start(next)&&!l.owns(first)&&l.owns(next),"replacement owner");
        check(!l.end(first)&&l.owns(next),"old service finalization cannot close new session");
        check(l.end(next)&&!l.end(next),"duplicate finalization ignored");
        check(l.start(first)&&l.clear()==first&&!l.owns(first),"disable clears owner");
        check(CpClimate.callbackInt(new Object[]{1})==1&&CpClimate.callbackInt(new Object[]{"private"})==Integer.MIN_VALUE,"raw numeric only");
        System.out.println("ProjectionLifecycleTest passed");
    }
}
