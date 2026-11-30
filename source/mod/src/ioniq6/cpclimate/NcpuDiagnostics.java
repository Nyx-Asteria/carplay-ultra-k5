package ioniq6.cpclimate;
import hmgapi.hook.ModContext;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import android.os.SystemClock;
import ioniq6.cpclimate.SessionLogPolicy.Category;
import ioniq6.cpclimate.SessionLogPolicy.Level;

/** One default-off diagnostic spool; no disk or USB IO on protocol threads.
 * Legacy observed events are not proof of originating session ownership. */
final class NcpuDiagnostics implements VsChannel.Log {
    private static final int PRE_LIMIT=128;
    private static final long PRE_AGE=120000;
    private final ModContext mod;
    private final SessionLogWriter writer;
    private final SessionLogPolicy policy=new SessionLogPolicy(EnumSet.of(Category.CLIMATE,Category.RADIO,Category.SXM,Category.AUDIO,Category.THEMES,Category.AIRPLAY));
    private final ArrayDeque<Entry> pre=new ArrayDeque<Entry>();
    private long generation=-1,sequence,reported,unknown;
    private static final class Entry {
        final DiagnosticEvent event;
        final long wall,mono,seq;
        Entry(DiagnosticEvent e,long w,long m,long s){event=e;wall=w;mono=m;seq=s;}
    }
    NcpuDiagnostics(ModContext mod,File dir){
        this.mod=mod;
        boolean on=mod.enabled()&&mod.settingBoolean("diagnostic_logging",false);
        writer=on?new SessionLogWriter(new File(dir,"ncpu-session-logs"),new SessionUsbExport(new SessionUsbDestination())):null;
        if(writer!=null){
            ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor(new ThreadFactory(){
                public Thread newThread(Runnable r){Thread t=new Thread(r,"ncpu-diagnostic-health");t.setDaemon(true);return t;}
            });
            timer.scheduleWithFixedDelay(new Runnable(){public void run(){try{idle();}catch(RuntimeException ignored){}}},30,30,TimeUnit.SECONDS);
        }
    }
    private boolean enabled(){return writer!=null&&mod.enabled()&&mod.settingBoolean("diagnostic_logging",false);}
    private String metadata(long wall,long mono,boolean established){
        return "package=nyx-carplay-ultra; version=1.0.0; firmware=260507; report_kind="+(established?"session":"startup_only")
            +"; session_established="+established+"; wall_anchor_ms="+wall+"; monotonic_anchor_ms="+mono
            +"; ultra="+mod.settingBoolean("ultra_theme",true)+"; sidebars="+mod.settingBoolean("ultra_sidebars",true)
            +"; ui_sync="+mod.settingBoolean("ultra_ui_sync",false)+"; vehicle="+mod.settingBoolean("k5_integration",true)
            +"; volume="+VolumePanel.requested(mod)+"; fm_discovery="+mod.settingBoolean("fm_discovery",false)
            +"; sxm="+mod.settingBoolean("sxm_schema_test",false);
    }
    synchronized void start(long g){
        if(!enabled()||generation==g)return;
        if(generation>=0)finish("superseded without finalization");
        long mono=SystemClock.elapsedRealtime(),wall=System.currentTimeMillis();
        policy.reset();generation=g;
        writer.start(g,metadata(wall,mono,true));
        while(!pre.isEmpty()){Entry e=pre.removeFirst();if(mono>=e.mono&&mono-e.mono<=PRE_AGE)write(g,e,"pre_session_observation");}
        reported=sequence;
        lifecycle("DiPO session start observed");
    }
    synchronized void finish(String reason){
        if(generation<0)return;
        if(writer!=null){
            lifecycle("DiPO session close observed");
            writer.finish(generation,reason+"; unclassified_events="+unknown,policy.suppressed());
        }
        generation=-1;unknown=0;policy.reset();pre.clear();reported=sequence;
    }
    synchronized void lifecycle(String text){
        // Only constant call-site messages; not native payloads or exception strings.
        if(!enabled())return;
        record(new DiagnosticEvent(Category.CORE,Level.INFO,text));
    }
    @Override public synchronized void log(String message){
        DiagnosticEvent event=DiagnosticEvent.from(message);
        if(event==null){if(enabled())unknown++;return;}
        if(event.level==Level.WARN||event.level==Level.ERROR)mod.log(event.message);
        if(enabled())record(event);
    }
    private void record(DiagnosticEvent event){
        Entry e=new Entry(event,System.currentTimeMillis(),SystemClock.elapsedRealtime(),++sequence);
        if(generation>=0)write(generation,e,"observed");
        else{
            if(pre.size()>=PRE_LIMIT)pre.removeFirst();
            pre.addLast(e);
        }
    }
    private void write(long g,Entry e,String attribution){
        String safe=policy.accept(e.event.level,e.event.category,e.event.message,e.mono);
        if(safe!=null)writer.recordAt(g,e.event.level,e.event.category,safe+" mono_ms="+e.mono+" attribution="+attribution,e.wall);
    }
    private String failure="",exportFailure="";
    private synchronized void idle(){
        if(!enabled())return;
        String f=writer.failure(),x=writer.exportFailure();
        if(!java.util.Objects.equals(f,failure)){failure=f;mod.log(f==null?"[diagnostic] writer recovered":"[diagnostic] writer failed (details withheld)");}
        if(!java.util.Objects.equals(x,exportFailure)){exportFailure=x;mod.log(x==null?"[diagnostic] USB export recovered":"[diagnostic] USB export failed (details withheld)");}
        if(generation>=0)return;
        long now=SystemClock.elapsedRealtime();boolean started=false;
        policy.reset();
        for(Entry e:pre)if(e.seq>reported&&now>=e.mono&&now-e.mono<=PRE_AGE){
            if(!started){writer.start(0,metadata(System.currentTimeMillis(),now,false));started=true;}
            write(0,e,"idle_observation");
        }
        if(started)writer.finish(0,"idle evidence; no established session; unclassified_events="+unknown,policy.suppressed());
        reported=sequence;unknown=0;
    }
}
