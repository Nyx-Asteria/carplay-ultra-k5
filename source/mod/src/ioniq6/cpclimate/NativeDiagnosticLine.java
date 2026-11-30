package ioniq6.cpclimate;
import java.util.regex.*;
import java.text.SimpleDateFormat;
import java.util.*;
/** Only fixed native markers and numeric values; never retains the original line. */
final class NativeDiagnosticLine {
    private static final Pattern HEADER=Pattern.compile("^(\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}\\.\\d{3})\\s+(\\d{1,10})\\s+\\d{1,10}\\s+[VDIWEF]\\s+TccCarPlay\\s*:\\s*(.{0,700})$");
    private static final Pattern INFO=Pattern.compile("cp-climate: NCPU INFO requested=([012]) applied=([012]) panels=(-?\\d{1,3}) scale=(\\d{1,3})");
    private static final Pattern SCALE=Pattern.compile("cp-climate: NCPU SCALE requested=([0-9]{2,3}) changed=([01])");
    private static final Pattern SETUP=Pattern.compile("cp-climate: NCPU SETUP offered=(\\d{1,3}) enabled=(\\d{1,3}) count=(\\d{1,6})");
    private static final Pattern STREAM=Pattern.compile("cp-climate: (vehicle state|uiSync|iAP) stream ([0-3]) set up on port (\\d{1,5}) \\(reply (-?\\d{1,10})\\)");
    private static final Pattern CLUSTER=Pattern.compile("cp-climate: Ultra experiment: cluster screen stream set up on port (\\d{1,5}) \\(reply (-?\\d{1,10})\\)");
    private static final Pattern UNSUPPORTED=Pattern.compile("Unsupported stream type\\s*[:=]?\\s*(\\d{1,5})");
    final long wall;
    final String message;
    private NativeDiagnosticLine(long wall,String message){this.wall=wall;this.message=message;}
    static NativeDiagnosticLine parse(String line,int pid,long now){
        if(line==null||line.length()>1024)return null;
        Matcher h=HEADER.matcher(line);
        if(!h.matches()||!Integer.toString(pid).equals(h.group(2)))return null;
        String body=h.group(3).trim(),event=classify(body);
        if(event==null)return null;
        try{
            Calendar cal=Calendar.getInstance();cal.setTimeInMillis(now);
            int year=cal.get(Calendar.YEAR);
            SimpleDateFormat fmt=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS",Locale.US);fmt.setLenient(false);
            long at=fmt.parse(year+"-"+h.group(1)).getTime();
            if(at>now+1000 && at-now>300L*86400000L)at=fmt.parse((year-1)+"-"+h.group(1)).getTime();
            if(at>now+1000||now-at>120000)return null;
            return new NativeDiagnosticLine(at,event);
        }catch(Exception e){return null;}
    }
    static String classify(String b){
        Matcher m=INFO.matcher(b);
        if(m.matches())return "[projection-theme] INFO display profile requested="+m.group(1)+" applied="+m.group(2)+" panels="+m.group(3)+" scale="+m.group(4);
        m=SCALE.matcher(b);
        if(m.matches())return "[projection-theme] scaling-only requested="+m.group(1)+" changed="+m.group(2);
        m=SETUP.matcher(b);
        if(m.matches()&&Integer.parseInt(m.group(1))<=127&&Integer.parseInt(m.group(2))<=127)
            return "[projection-theme] SETUP masks offered="+m.group(1)+" enabled="+m.group(2)+" count="+m.group(3);
        m=STREAM.matcher(b);
        if(m.matches())return "[projection] stream lane="+m.group(2)+" port="+m.group(3)+" reply="+m.group(4);
        m=CLUSTER.matcher(b);
        if(m.matches())return "[projection] cluster stream port="+m.group(1)+" reply="+m.group(2);
        m=UNSUPPORTED.matcher(b);
        if(m.matches())return "[projection] unsupported stream type="+m.group(1);
        if(b.equals("cp-climate: SETUP without vehicleStateProtocol from the phone: reply unchanged"))return "[projection-theme] VSP not offered";
        if(b.equals("cp-climate: SETUP dynamic schema unavailable; reply unchanged"))return "[projection-theme] SETUP schema unavailable";
        if(b.equals("### cp-climate: dynamic vehicleStateProtocolInfo unavailable; OEM negotiation retained"))return "[projection-theme] INFO schema unavailable";
        if(b.equals("cp-climate: SETUP malformed OEM enabledFeatures; reply unchanged"))return "[projection-theme] SETUP malformed OEM features";
        if(b.equals("Modes changed"))return "[projection] mode transition reported";
        return null;
    }
}
