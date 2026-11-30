package ioniq6.cpclimate;
public final class DiagnosticEventTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        for(String s:new String[]{
            "[seat-command] #1 driver binder=accepted requested=8 before=2 generation=7",
            "[seat-command] #1 driver BCM matched requested=8 actual=8 elapsed=31ms",
            "[climate-passenger] #2 binder=accepted raw=19 expected=75.0 unit=F",
            "[climate-passenger] #2 no fresh normal DATC feedback expected=75.0 actual=NaN callbackFresh=false callbackState=65535 statusRaw=18.0 sync=0.0 unit=2 elapsed=3001ms",
            "[radio-source] acquired target=13 request=4 audioMode=4 stream=41 elapsed_ms=310",
            "[audio-bose] Centerpoint mode=4 stream=41 availability=1 setting=0",
            "[audio] main=14 14=5 13=2 mute=false",
            "VS0 new session: fresh vehicle state generation=7",
            "[radio-sxm] native tune opaqueID=1 serviceID=700 result=0; awaiting OEM feedback"})
            check(DiagnosticEvent.from(s)!=null,s);
        for(String s:new String[]{"SYNC phone: private body","VS phone pressed foo secret",
            "[audio] main=14 token=abc","VS0 connection opened peer=192.168.1.2",
            "[radio-source] requested target=2 request=1 private","[seat-command] #1 driver BCM matched requested=8 actual=8 elapsed=1ms\\nprivate",
            "VS car set title to private track","[radio-sxm] decoded catalog count=1 device=secret"})
            check(DiagnosticEvent.from(s)==null,"reject "+s);
        check("CAR read failed (details withheld)".equals(DiagnosticEvent.from("CAR read failed: private detail").message),"strip exception");
        System.out.println("DiagnosticEventTest passed");
    }
}
