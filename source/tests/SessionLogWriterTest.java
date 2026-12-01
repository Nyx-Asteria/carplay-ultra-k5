package ioniq6.cpclimate;
import java.io.*;
import static ioniq6.cpclimate.SessionLogPolicy.Level.*;
import static ioniq6.cpclimate.SessionLogPolicy.Category.*;
public final class SessionLogWriterTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    static String read(File f)throws Exception{
        BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(f),"UTF-8"));
        StringBuilder b=new StringBuilder();try{String s;while((s=r.readLine())!=null)b.append(s).append('\n');}finally{r.close();}return b.toString();
    }
    public static void main(String[] args)throws Exception{
        File root=File.createTempFile("cpul-log-test","");check(root.delete());check(root.mkdir());
        try{
            String recovered="2026-01-01_00-00-00_session-3_"+java.util.UUID.randomUUID();
            File unfinished=new File(root,recovered+".open");check(unfinished.mkdir());
            SessionLogWriter.writeText(new File(unfinished,"session.log"),"old data");
            SessionLogWriter w=new SessionLogWriter(root,null,java.util.EnumSet.of(RADIO));
            w.start(7,"firmware=test");
            w.record(7,INFO,CORE,"connected");
            long nativeAt=System.currentTimeMillis()-2000;
            w.recordAt(7,INFO,CORE,"native event",nativeAt);
            w.record(6,INFO,CORE,"wrong generation");
            w.record(7,ERROR,RADIO,"failed");
            w.record(7,INFO,THEMES,"[theme-sync] negotiated traffic panels=[Cluster_Display]");
            w.record(7,INFO,THEMES,"[projection-theme] offered altScreen=1");
            w.record(7,INFO,THEMES,"[projection-theme] INFO display profile requested=2 applied=0");
            w.record(7,INFO,THEMES,"[projection-theme] SETUP display profile configured=2");
            w.record(7,INFO,THEMES,"[listener] cluster ready port=7132 elapsed_ms=1");
            w.record(7,INFO,CLIMATE,"[seat-command] #1 driver BCM matched requested=8 actual=8");
            w.record(7,INFO,CLIMATE,"[seat-command] #2 driver USM timeout follow-up raw=7 generation=7");
            long observedEnd=System.currentTimeMillis();
            w.record(7,INFO,CORE,"late teardown closed");
            w.finishAt(7,"unknown",3,observedEnd);
            w.shutdown();check(w.await(10000));check(w.failure()==null);
            check(read(new File(root,recovered+"/summary.txt")).contains("recovered unfinished session"));
            File session=null;for(File f:root.listFiles())if(f.getName().contains("session-7_"))session=f;
            check(session!=null&&!session.getName().endsWith(".open"));
            check(read(new File(session,"session.log")).contains("connected"));
            check(read(new File(session,"session.log")).contains(nativeAt+" INFO CORE native event"));
            check(!read(new File(session,"session.log")).contains("wrong generation"));
            check(read(new File(session,"errors.log")).contains("failed"));
            check(read(new File(session,"diagnostics/radio.log")).contains("failed"));
            check(!new File(session,"diagnostics/themes.log").exists());
            check(read(new File(session,"summary.txt")).contains("theme_panels="));
            check(read(new File(session,"summary.txt")).contains("policy_suppressed=3"));
            check(read(new File(session,"summary.txt")).contains("end_ms="+observedEnd));
            check(read(new File(session,"session.log")).contains("late teardown closed"));
            String summary=read(new File(session,"summary.txt"));
            check(summary.contains("setup_offered="));
            check(summary.contains("cluster_listener_ready="));
            check(summary.contains("last_seat_bcm_result="));
            check(summary.contains("events_themes=5"));
            check(summary.contains("info_display_profile=")&&summary.contains("setup_display_profile="));
            check(summary.contains("last_seat_usm_timeout="));
            check(summary.contains("error_count=1"));
            check(summary.contains("first_event_ms="+nativeAt));
            // Repeated idle reports cannot crowd out an established session.
            SessionLogWriter idle=new SessionLogWriter(root);
            for(int i=0;i<6;i++){
                idle.start(0,"report_kind=startup_only; session_established=false");
                idle.record(0,INFO,CORE,"idle evidence "+i);
                idle.finish(0,"idle report",0);
            }
            idle.shutdown();check(idle.await(10000));check(idle.failure()==null);
            int reports=0;
            for(File f:root.listFiles())if(f.getName().contains("_session-0_")&&SessionUsbExport.sessionName(f.getName()))reports++;
            check(reports==SessionLogWriter.MAX_STARTUP_REPORTS&&session.isDirectory());
            SessionLogWriter.delete(new File(root,recovered));
            // Fill the remaining capacity with established records; idle admission
            // must decline rather than delete any of them.
            for(File f:root.listFiles())if(f.getName().contains("_session-0_"))SessionLogWriter.delete(f);
            for(int i=0;i<SessionLogWriter.MAX_SESSIONS-1;i++){
                File established=new File(root,"2026-01-01_00-00-00_session-"+(100+i)+"_"+java.util.UUID.randomUUID());
                check(established.mkdir());
            }
            SessionLogWriter full=new SessionLogWriter(root);
            full.start(0,"report_kind=startup_only");
            full.record(0,INFO,CORE,"should not replace a real session");
            full.finish(0,"idle report",0);
            full.shutdown();check(full.await(10000));check(full.failure()==null);
            int real=0;
            for(File f:root.listFiles())if(SessionUsbExport.sessionName(f.getName())){
                check(!f.getName().contains("_session-0_"));real++;
            }
            check(real==SessionLogWriter.MAX_SESSIONS&&session.isDirectory());
            // Disable must drain local lifecycle events, stop idle exporter,
            // and refuse subsequent records. No USB mount required.
            File disableRoot=new File(root,"disable");check(disableRoot.mkdir());
            SessionLogWriter disabled=new SessionLogWriter(disableRoot,new SessionUsbExport(new SessionUsbDestination()));
            disabled.start(42,"firmware=test");
            disabled.record(42,INFO,CORE,"before disable");
            disabled.finish(42,"mod disabled",0);
            disabled.shutdown();
            disabled.start(43,"must not start");
            check(disabled.await(10000));check(disabled.awaitExporter(10000));
            File[] finalReports=disableRoot.listFiles();
            check(finalReports!=null&&finalReports.length==1);
            check(SessionUsbExport.sessionName(finalReports[0].getName()));
            check(read(new File(finalReports[0],"summary.txt")).contains("mod disabled"));
            check(read(new File(finalReports[0],"session.log")).contains("before disable"));
            System.out.println("SessionLogWriterTest passed");
        }finally{SessionLogWriter.delete(root);}
    }
}
