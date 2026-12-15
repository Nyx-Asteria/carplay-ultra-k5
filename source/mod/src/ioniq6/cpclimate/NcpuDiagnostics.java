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
    private final LinkedHashMap<String,Long> coreRecent=new LinkedHashMap<String,Long>();
    private synchronized void core(Level level,String text){
        long now=SystemClock.elapsedRealtime();
        String message=(level==Level.ERROR?"[Error] ":level==Level.WARN?"[Warning] ":"[Status] ")+text;
        Long previous=coreRecent.get(message);
        if(previous!=null&&now-previous<10000)return;
        if(coreRecent.size()>=128)coreRecent.remove(coreRecent.keySet().iterator().next());
        coreRecent.put(message,now);
        mod.log(message);
        if(enabled())record(new DiagnosticEvent(Category.CORE,level,"[core] "+message));
    }
    private final ArrayDeque<Entry> pre=new ArrayDeque<Entry>();
    private long generation=-1,sequence,reported,unknown;
    private long startedWall=-1,previousEndedWall=-1;
    private long endingMono=-1,endingWall=-1;
    private String endingReason;
    private ScheduledExecutorService timer;
    private NativeDiagnosticCapture nativeCapture;
    private volatile boolean stopped;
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
            timer=Executors.newSingleThreadScheduledExecutor(new ThreadFactory(){
                public Thread newThread(Runnable r){Thread t=new Thread(r,"ncpu-diagnostic-health");t.setDaemon(true);return t;}
            });
            timer.scheduleWithFixedDelay(new Runnable(){public void run(){try{idle();}catch(RuntimeException ignored){}}},30,30,TimeUnit.SECONDS);
        }
    }
    private boolean enabled(){return !stopped&&writer!=null&&mod.enabled()&&mod.settingBoolean("diagnostic_logging",false);}
    boolean captureEnabled(){return enabled();}
    @Override public boolean telemetryEnabled(){return enabled();}
    @Override public synchronized void owned(VsChannel.Epoch owner,String message){
        if(!enabled()||owner==null||owner.generation!=generation||!owner.active)return;
        if(endingMono>=0 && !message.contains("state=closed"))return;
        DiagnosticEvent event=DiagnosticEvent.owned(message);
        if(event==null){unknown++;return;}
        Entry e=new Entry(event,
                System.currentTimeMillis(),SystemClock.elapsedRealtime(),++sequence);
        write(generation,e,endingMono>=0?"owned_teardown":"owned_observation");
    }
    synchronized void startNative(){
        if(enabled()&&nativeCapture==null){nativeCapture=new NativeDiagnosticCapture(this);nativeCapture.start();}
    }
    /** Settings are restart-applied. Disabling stops new capture/export,
     * drains the writer locally and leaves finalized reports for next boot. */
    void shutdown(String reason){
        NativeDiagnosticCapture capture;
        synchronized(this){
            if(stopped)return;
            finish(reason);
            stopped=true;pre.clear();
            if(timer!=null)timer.shutdownNow();
            if(writer!=null)writer.shutdown();
            capture=nativeCapture;nativeCapture=null;
        }
        if(capture!=null)capture.stopCapture();
    }

    synchronized void nativeObservation(NativeDiagnosticLine event){
        if(!enabled()||event.wall<=previousEndedWall)return;
        long now=System.currentTimeMillis(),mono=SystemClock.elapsedRealtime();
        // Original logcat wall time; elapsed time is an estimate based on arrival anchor.
        long age=now-event.wall;
        if(age<0||age>120000||mono<age)return;
        DiagnosticEvent decoded=new DiagnosticEvent(Category.THEMES,Level.INFO,event.message);
        Entry e=new Entry(decoded,event.wall,mono-age,++sequence);
        if(generation<0){
            if(pre.size()>=PRE_LIMIT)pre.removeFirst();
            pre.addLast(e);
        }else if(event.wall>=startedWall-120000 && (endingWall<0||event.wall<=endingWall+2000))
            write(generation,e,event.wall<startedWall?"native_pre_session_estimated":"native_wall_estimated");
    }
    private String metadata(long wall,long mono,boolean established){
        return "package=nyx-carplay-ultra; version=1.0.1; target_firmware=260903; report_kind="+(established?"session":"startup_only")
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
        policy.reset();generation=g;startedWall=wall;
        writer.start(g,metadata(wall,mono,true));
        while(!pre.isEmpty()){Entry e=pre.removeFirst();if(mono>=e.mono&&mono-e.mono<=PRE_AGE)write(g,e,"pre_session_observation");}
        reported=sequence;
        core(Level.INFO,"CarPlay session started");
        lifecycle("DiPO session start observed");
    }
    synchronized void endObserved(String reason){
        if(generation<0||endingMono>=0)return;
        core(Level.INFO,"CarPlay session ended");
        lifecycle("DiPO finalization observed; teardown window opened");
        endingMono=SystemClock.elapsedRealtime();endingWall=System.currentTimeMillis();endingReason=reason;
        final long g=generation;
        timer.schedule(new Runnable(){public void run(){
            synchronized(NcpuDiagnostics.this){if(generation==g&&endingMono>=0)finish(endingReason);}
        }},2,TimeUnit.SECONDS);
    }
    synchronized void finish(String reason){
        if(generation<0)return;
        long now=System.currentTimeMillis();
        if(writer!=null){
            writer.record(generation,Level.INFO,Category.CORE,"DiPO report closed; mono_ms="+SystemClock.elapsedRealtime());
            writer.finishAt(generation,(endingReason==null?reason:endingReason)+"; unclassified_events="+unknown,policy.suppressed(),endingWall<0?now:endingWall);
        }
        previousEndedWall=now;generation=-1;endingMono=endingWall=-1;endingReason=null;
        unknown=0;policy.reset();pre.clear();reported=sequence;
    }
    synchronized void lifecycle(String text){
        // Only constant call-site messages; not native payloads or exception strings.
        if(!enabled())return;
        record(new DiagnosticEvent(Category.CORE,Level.INFO,text));
    }
    @Override public synchronized void log(String message){
        DiagnosticEvent event=DiagnosticEvent.from(message);
        if(event==null){if(enabled())unknown++;return;}
        if(event.level==Level.WARN||event.level==Level.ERROR)core(event.level,event.message);
        if(enabled())record(event);
    }
    private void record(DiagnosticEvent event){
        Entry e=new Entry(event,System.currentTimeMillis(),SystemClock.elapsedRealtime(),++sequence);
        if(generation>=0){
            if(endingMono<0)write(generation,e,"observed");
            else if(event.message.contains("connection ended")||event.message.contains("connection closed")||event.message.contains("closed"))
                write(generation,e,"teardown_observation");
        }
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
        if(!java.util.Objects.equals(f,failure)){failure=f;core(f==null?Level.INFO:Level.ERROR,f==null?"Diagnostic writer ready":"Diagnostic writer failed");}
        if(!java.util.Objects.equals(x,exportFailure)){exportFailure=x;core(x==null?Level.INFO:Level.ERROR,x==null?"USB export ready":"USB export failed");}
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
