package ioniq6.cpclimate;

import java.util.regex.Pattern;
import ioniq6.cpclimate.SessionLogPolicy.Category;
import ioniq6.cpclimate.SessionLogPolicy.Level;

/** Exact grammar allowlist for legacy log call sites. Unknown free-form text is
 * never persisted, even if a heuristic sanitizer would have accepted it. */
final class DiagnosticEvent {
    final Category category;
    final Level level;
    final String message;
    DiagnosticEvent(Category c,Level l,String m){category=c;level=l;message=m;}
    private static final String N="-?[0-9]{1,18}";
    private static final String F="(?:-?[0-9]{1,12}(?:\\.[0-9]{1,12})?|NaN|Infinity|-Infinity)";
    private static final String SIDE="(?:driver|passenger)";
    private static final Pattern SEAT=Pattern.compile("(?:\\[seat-command\\] #"+N+" "+SIDE+" superseded by #"+N+"; )?\\[seat-command\\] #"+N+" "+SIDE+" (?:binder=accepted requested="+N+" before="+N+" generation="+N+"|(?:BCM matched|BCM unavailable|BCM unconfirmed|already at requested state|session changed) requested="+N+" actual="+N+" elapsed="+N+"ms)");
    private static final Pattern TEMP=Pattern.compile("\\[climate-passenger\\] (?:#"+N+" superseded; )?#"+N+" (?:binder=accepted raw="+N+" expected="+F+" unit=[CF]|(?:session changed|unit changed|DATC matched|DATC mismatch|no fresh normal DATC feedback) expected="+F+" actual="+F+" callbackFresh=(?:true|false) callbackState="+N+" statusRaw="+F+" sync="+F+" unit="+N+" elapsed="+N+"ms)");
    private static final Pattern SOURCE=Pattern.compile("\\[radio-source\\] (?:requested|accepted|rejected|superseded|observation_incomplete|acquired|ownership_lost|sustained|observation_complete|acquired_at_deadline|accepted_without_acquisition|request_unconfirmed|transition) target="+N+" request="+N+"(?: audioMode="+N+" stream="+N+")?(?: elapsed_ms="+N+")?");
    private static final Pattern BOSE=Pattern.compile("\\[audio-bose\\] Centerpoint mode="+N+" stream="+N+" availability="+N+" setting="+N);
    private static final Pattern AUDIO=Pattern.compile("\\[audio\\] main="+N+" (?:[0-9]{1,3}="+N+" )*(?:mute=(?:true|false))?");
    private static final Pattern VS=Pattern.compile("VS[01] (?:connection opened|listening on port "+N+"|joins the session's vehicle state|new session: fresh vehicle state generation="+N+"|no keys from the SETUP: closed|no matching projection epoch; closed|a frame didn't authenticate: closed|implausible package size "+N+": closed|connection closed by the phone after "+N+" message\\(s\\))");
    private static final Pattern VOLUME=Pattern.compile("\\[audio\\] (?:stream "+N+" set to "+N+" for the phone|muted for the phone|un-muted for the phone|queue full; (?:level|mute) dropped)");
    private static final Pattern SCHEMA=Pattern.compile("\\[schema\\] reduced profile vehicle=(?:true|false) volume=(?:true|false)");
    private static final Pattern SXM=Pattern.compile("\\[radio-sxm\\] (?:decoded catalog count="+N+"|requested decoded OEM channel catalog|current channel artwork accepted|opaqueID="+N+" serviceID="+N+" display_number="+N+"|native tune opaqueID="+N+" serviceID="+N+" result="+N+"; awaiting OEM feedback|requested ID withheld by live eligibility checks|activation expired; pending tune discarded)");
    private static final Pattern FM=Pattern.compile("\\[radio\\] (?:FM tune "+N+" kHz accepted=(?:true|false)|FM seek (?:up|down) dispatched|command queue full; request withheld)");
    private static final Pattern RADIO_OBSERVATION=Pattern.compile("\\[radio-meta\\] (?:RDS PI matched frequency="+N+"|HD observation frequency="+N+" band="+N+" value="+N+" program="+N+")");
    private static final Pattern CATALOG=Pattern.compile("\\[radio-catalog\\] OEM cached entries="+N+" valid="+N);
    private static final Pattern UI=Pattern.compile("\\[ui-sync\\] (?:listener ready|listener stopped|connection opened|missing keys; closed|frame buffer limit; closed|authentication failed; closed|invalid package size; closed|connection error|closed packages="+N+" replies="+N+" malformed="+N+" rx_bytes="+N+")");
    private static final Pattern CLUSTER=Pattern.compile("\\[cluster-sink\\] (?:connection opened|connection error|closed without session association)");
    private static final Pattern OWNED=Pattern.compile("(?:\\[vsp-traffic\\] lane=[01] state=(?:no_owned_writer|(?:open|closed) rx_bytes="+N+" tx_bytes="+N+" rx_messages="+N+" tx_messages="+N+" rx_age_ms="+N+" tx_age_ms="+N+")|\\[projection-audio\\] mode="+N+" stream="+N+" foreground=(?:dipo|other|unknown)|\\[projection-lifecycle\\] (?:screen timeout observed|decode_failure raw="+N+"|finalization raw="+N+"|start transport_raw="+N+")|\\[cluster-sink\\] state=(?:open|closed) rx_bytes="+N+" elapsed_ms="+N+")");
    static DiagnosticEvent owned(String m){
        if(m==null||m.length()>1024||!OWNED.matcher(m).matches())return null;
        Category c=m.startsWith("[projection-audio]")?Category.AUDIO:m.startsWith("[cluster-sink]")?Category.THEMES:Category.CORE;
        Level l=m.contains("screen timeout")||m.contains("decode_failure")?Level.WARN:Level.INFO;
        return new DiagnosticEvent(c,l,m);
    }
    static DiagnosticEvent from(String m){
        if(m==null||m.length()>1024)return null;
        if(SEAT.matcher(m).matches()||TEMP.matcher(m).matches())return event(Category.CLIMATE,m);
        if(SOURCE.matcher(m).matches()||FM.matcher(m).matches()||RADIO_OBSERVATION.matcher(m).matches()||CATALOG.matcher(m).matches())return event(Category.RADIO,m);
        if(SXM.matcher(m).matches())return event(Category.SXM,m);
        if(UI.matcher(m).matches()||CLUSTER.matcher(m).matches())return event(Category.THEMES,m);
        if(AUDIO.matcher(m).matches()||BOSE.matcher(m).matches()||VOLUME.matcher(m).matches())return event(Category.AUDIO,m);
        if(VS.matcher(m).matches()||SCHEMA.matcher(m).matches())return event(Category.CORE,m);
        if(m.equals("VS phone reads the vehicle description")||m.equals("VS phone is ready for notifications (not shown by M3)")
            ||m.equals("CAR temperature listener registered")||m.equals("[vehicle] page schema installed")
            ||m.equals("[radio] European DAB service omitted"))return event(Category.CORE,m);
        if(m.equals("[climate] command batch withheld: stale owner or queue capacity")
            ||m.equals("[climate] discarded finalized session's pending commands")
            ||m.equals("[climate-command] temperature withheld: OEM unit unavailable")
            ||m.equals("[climate-command] temperature withheld: OEM unit changed or unavailable"))return event(Category.CLIMATE,m);
        // Error evidence without exception text, arguments, filenames, IDs or payloads.
        if(m.startsWith("VS0 connection ended:")||m.startsWith("VS1 connection ended:"))return new DiagnosticEvent(Category.CORE,Level.WARN,m.substring(0,3)+" connection ended (details withheld)");
        if(m.startsWith("CAR read failed:"))return new DiagnosticEvent(Category.CLIMATE,Level.WARN,"CAR read failed (details withheld)");
        if(m.startsWith("[audio] read failed:"))return new DiagnosticEvent(Category.AUDIO,Level.WARN,"audio read failed (details withheld)");
        return null;
    }
    private static DiagnosticEvent event(Category c,String m){
        Level l=m.contains("unconfirmed")||m.contains("unavailable")||m.contains("withheld")||m.contains("failed")||m.contains("queue full")||m.contains("expired")||m.contains("ownership_lost")||m.contains("no fresh")||m.contains("didn't authenticate")?Level.WARN:Level.INFO;
        return new DiagnosticEvent(c,l,m);
    }
}
