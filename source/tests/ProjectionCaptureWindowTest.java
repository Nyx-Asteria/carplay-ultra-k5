package ioniq6.cpclimate;

public final class ProjectionCaptureWindowTest {
    static void check(boolean condition){if(!condition)throw new AssertionError();}
    public static void main(String[] args){
        ProjectionCaptureWindow w=new ProjectionCaptureWindow();
        check(!w.accept(10000,10000));
        check(!w.begin(10000));
        check(!w.accept(8999,10000));
        check(w.accept(9000,10000));
        check(!w.accept(11001,10000));
        check(w.accept(10001,10001));
        check(w.accept(10001,10001)); // same-timestamp messages in live reader
        check(w.begin(16000));
        check(!w.accept(10001,16000)); // no replay at/below prior high water
        check(w.accept(10002,16000)); // evidence from retry delay
        check(w.accept(15000,16000));
        check(w.accept(15000,16000));
        check(w.begin(40000));
        check(!w.accept(29999,40000));
        check(w.accept(30000,40000));
        check(!w.accept(41001,40000));
        check(w.begin(5000)); // backward clock correction re-establishes initial floor
        check(!w.accept(3999,5000));
        check(w.accept(4000,5000));
        check(!w.accept(30000,5000));
        ProjectionCaptureWindow empty=new ProjectionCaptureWindow();
        empty.begin(10000);
        empty.begin(15000);
        check(!empty.accept(8999,15000));
        check(empty.accept(9000,15000));
        System.out.println("ProjectionCaptureWindowTest passed");
    }
}
