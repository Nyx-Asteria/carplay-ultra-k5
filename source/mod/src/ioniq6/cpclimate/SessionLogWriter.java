package ioniq6.cpclimate;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/** Single writer; callers never perform disk IO. One instance owns one local spool. */
final class SessionLogWriter {
    static final int MAX_SESSIONS = 20;
    static final int MAX_STARTUP_REPORTS = 4;
    static final long MAX_TOTAL = 64L * 1024 * 1024;
    static final long MAX_SESSION = 8L * 1024 * 1024;
    static final int MAX_QUEUE = 2048;
    private static final long ERROR_RESERVE = 512 * 1024;
    private final File root;
    private final SessionUsbExport exporter;
    private final Object exportMonitor=new Object();
    private final Object spoolLock=new Object();
    private volatile File exporting;
    private volatile boolean spoolReady;
    private Thread exportWorker;
    private boolean exportRequested;
    private volatile String exportFailure;
    String exportFailure() { return exportFailure; }
    private final ArrayBlockingQueue<Event> queue = new ArrayBlockingQueue<Event>(MAX_QUEUE);
    private final AtomicLong lost = new AtomicLong();
    private final Thread worker;
    private volatile String failure;
    private volatile boolean closed;
    private File directory;
    private FileOutputStream normal, errors;
    private final EnumMap<SessionLogPolicy.Category,FileOutputStream> diagnostics = new EnumMap<SessionLogPolicy.Category,FileOutputStream>(SessionLogPolicy.Category.class);
    private final EnumSet<SessionLogPolicy.Category> enabledDiagnostics;
    private long diagnosticBytes;
    private long start, written, errorBytes, suppressed, generation;
    private final ArrayList<String> coreMessages=new ArrayList<String>();
    private long coreOverflow;
    private final LinkedHashMap<String,String> milestones=new LinkedHashMap<String,String>();
    private String currentId;
    private final EnumMap<SessionLogPolicy.Category,Long> eventCounts=new EnumMap<SessionLogPolicy.Category,Long>(SessionLogPolicy.Category.class);
    private long warningCount,errorCount,firstEventAt,lastEventAt;

    private static final class Event {
        final int kind;
        final long time, generation;
        final String text;
        final boolean important;
        SessionLogPolicy.Category category;
        Event(int kind, long time, long generation, String text, boolean important) {
            this.kind=kind; this.time=time; this.generation=generation; this.text=text; this.important=important;
        }
    }
    SessionLogWriter(File root) { this(root,null); }
    SessionLogWriter(File root, SessionUsbExport exporter) { this(root,exporter,EnumSet.noneOf(SessionLogPolicy.Category.class)); }
    SessionLogWriter(File root, SessionUsbExport exporter, EnumSet<SessionLogPolicy.Category> enabledDiagnostics) {
        this.root=root;
        this.enabledDiagnostics=enabledDiagnostics.clone();
        this.exporter=exporter;
        worker=new Thread(new Runnable(){ public void run(){ loop(); } }, "ncpu-session-log");
        worker.setDaemon(true);
        worker.start();
        if(exporter!=null) {
            exportWorker=new Thread(new Runnable(){public void run(){exportLoop();}},"ncpu-usb-export");
            exportWorker.setDaemon(true); exportWorker.start();
        }
    }
    String failure() { return failure; }
    void start(long generation, String metadata) {
        offer(new Event(1,System.currentTimeMillis(),generation,SessionLogPolicy.sanitize(metadata),true));
    }
    void record(long generation, SessionLogPolicy.Level level, SessionLogPolicy.Category category, String safe) {
        recordAt(generation,level,category,safe,System.currentTimeMillis());
    }
    void recordAt(long generation, SessionLogPolicy.Level level, SessionLogPolicy.Category category, String safe,long at) {
        if (safe == null) return;
        Event e=new Event(0,at,generation,level+" "+category+" "+SessionLogPolicy.sanitize(safe),
            level==SessionLogPolicy.Level.ERROR || level==SessionLogPolicy.Level.WARN);
        e.category=category;
        offer(e);
    }
    void finish(long generation, String reason, long suppressed) {
        finishAt(generation,reason,suppressed,System.currentTimeMillis());
    }
    void finishAt(long generation,String reason,long suppressed,long endMillis) {
        offer(new Event(2,endMillis,generation,SessionLogPolicy.sanitize(reason)+"; policy_suppressed="+suppressed,true));
    }
    // Reserve capacity for lifecycle and error events. On overload evict ordinary messages first.
    private synchronized void offer(Event e) {
        if(closed) return;
        if(!e.important && queue.remainingCapacity() <= 128) { lost.incrementAndGet(); return; }
        if(queue.offer(e)) return;
        if(e.important) {
            for(Event old:queue) if(old.kind==0 && !old.important && queue.remove(old)) {
                lost.incrementAndGet();
                if(queue.offer(e)) return;
                break;
            }
            if(e.kind!=0) {
                for(Event old:queue) if(old.kind==0 && queue.remove(old)) {
                    lost.incrementAndGet();
                    if(queue.offer(e)) return;
                    break;
                }
            }
        }
        lost.incrementAndGet();
        if(e.kind!=0) failure="session lifecycle queue exhausted";
    }
    synchronized void shutdown() { closed=true; requestExport(); }
    boolean awaitExporter(long millis)throws InterruptedException{
        Thread t=exportWorker;if(t==null)return true;
        t.join(millis);return !t.isAlive();
    }
    boolean await(long millis) throws InterruptedException { worker.join(millis); return !worker.isAlive(); }
    private void loop() {
        long last=androidIndependentMonotonic();
        try {
            ensureDir(root);
            recover(root);
            spoolReady=true;
            requestExport();
            prune(false);
            while(!closed || !queue.isEmpty()) {
                Event e=queue.poll(250,TimeUnit.MILLISECONDS);
                if(e!=null) {
                    try {
                        if(e.kind==1) {
                            if(directory!=null) complete(e.time,"superseded without finalization");
                            begin(e);
                        } else if(directory!=null && generation==e.generation) {
                            if(e.kind==2) complete(e.time,e.text);
                            else append(e);
                        }
                    } catch(IOException ex) {
                        failure=ex.toString(); abandon();
                    }
                }
                long now=androidIndependentMonotonic();
                if(now-last>=5000) {
                    try { sync(); } catch(IOException ex){ failure=ex.toString(); abandon(); }
                    last=now;
                }
            }
            if(directory!=null) complete(System.currentTimeMillis(),"logger shutdown; session end not observed");
        } catch(Exception e) { failure=e.toString(); }
        finally { abandon(); }
    }
    private static long androidIndependentMonotonic(){ return System.nanoTime()/1000000L; }
    private void begin(Event e) throws IOException {
        if(e.generation==0) {
            // Idle reports may replace older idle reports, never established sessions.
            if(!pruneForStartup())return;
        } else prune(true);
        coreMessages.clear(); coreOverflow=0; milestones.clear(); eventCounts.clear(); warningCount=errorCount=0;
        firstEventAt=lastEventAt=e.time;
        start=e.time; generation=e.generation; written=0; errorBytes=0; diagnosticBytes=0; suppressed=0;
        currentId=new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss",Locale.US).format(new Date(start))
            +"_session-"+generation+"_"+UUID.randomUUID().toString();
        directory=new File(root,currentId+".open");
        ensureDir(directory);
        normal=new FileOutputStream(new File(directory,"session.log"));
        errors=new FileOutputStream(new File(directory,"errors.log"));
        writeText(new File(directory,"summary.txt"),"generation="+generation+"\nstart_ms="+start+"\n"+e.text+"\n");
        append(new Event(0,e.time,generation,generation==0?"INFO CORE idle evidence report opened":"INFO CORE session started",false));
        sync();
    }
    private void append(Event e) throws IOException {
        summarize(e);
        String prefix=e.text.startsWith("ERROR ")?"[Error]":e.text.startsWith("WARN ")?"[Warning]":"[Status]";
        byte[] b=(prefix+" "+e.time+" "+e.text+"\n").getBytes("UTF-8");
        if(written+diagnosticBytes+b.length <= MAX_SESSION-ERROR_RESERVE-65536) { normal.write(b); written+=b.length; }
        else suppressed++;
        if(e.important && errorBytes+b.length<=ERROR_RESERVE) { errors.write(b); errorBytes+=b.length; }
        else if(e.important) suppressed++;
        if(e.category!=null && enabledDiagnostics.contains(e.category)) {
            if(written+diagnosticBytes+b.length <= MAX_SESSION-ERROR_RESERVE-65536) {
                FileOutputStream stream=diagnostics.get(e.category);
                if(stream==null) {
                    File d=new File(directory,"diagnostics"); ensureDir(d);
                    stream=new FileOutputStream(new File(d,e.category.name().toLowerCase(Locale.US)+".log"));
                    diagnostics.put(e.category,stream);
                }
                stream.write(b); diagnosticBytes+=b.length;
            } else suppressed++;
        }
    }
    private void summarize(Event e) {
        if(e.category==null)return;
        Long count=eventCounts.get(e.category);
        eventCounts.put(e.category,count==null?1L:count+1);
        firstEventAt=Math.min(firstEventAt,e.time); lastEventAt=Math.max(lastEventAt,e.time);
        String s=e.text;
        int coreAt=s.indexOf("[core] ");
        if(coreAt>=0){
            String message=s.substring(coreAt+7);
            int metadata=message.indexOf(" mono_ms=");
            if(metadata>=0)message=message.substring(0,metadata);
            if(message.startsWith("[Status] ")||message.startsWith("[Warning] ")||message.startsWith("[Error] ")){
                if(coreMessages.size()<256)coreMessages.add(message);
                else coreOverflow++;
            }
        }
        if(s.startsWith("WARN "))warningCount++;
        if(s.startsWith("ERROR "))errorCount++;
        String key=null;
        if(s.contains("[theme-sync] negotiated traffic panels="))key="theme_panels";
        else if(s.contains("[theme-sync] first message for Center_Display"))key="center_negotiated";
        else if(s.contains("[theme-sync] first message for Cluster_Display"))key="cluster_negotiated";
        else if(s.contains("first picture shown")||s.contains("firstFrame=true"))key="video_first_frame";
        else if(s.contains("player ready"))key="video_ready";
        else if(s.contains("[projection-theme] offered"))key="setup_offered";
        else if(s.contains("[projection-theme] enabled"))key="setup_enabled";
        else if(s.contains("[projection-theme] display registration"))key="display_registration";
        else if(s.contains("[projection-theme] INFO display profile"))key="info_display_profile";
        else if(s.contains("[projection-theme] SETUP display profile"))key="setup_display_profile";
        else if(s.contains("[listener] cluster ready"))key="cluster_listener_ready";
        else if(s.contains("[listener] uiSync ready"))key="uisync_listener_ready";
        else if(s.contains("[listener] cluster first bytes="))key="cluster_first_bytes";
        else if(s.contains("[listener] cluster stream closed bytes="))key="cluster_stream_end";
        else if(s.contains("[seat-command]")&&s.contains("binder=accepted"))key="last_seat_binder_accepted";
        else if(s.contains("[seat-command]")&&(s.contains("BCM matched")||s.contains("BCM unconfirmed")||s.contains("BCM unavailable")||s.contains("already at requested state")))key="last_seat_bcm_result";
        else if(s.contains("[seat-command]")&&s.contains("USM timeout follow-up"))key="last_seat_usm_timeout";
        else if(s.contains("[seat-feedback] notification"))key="last_seat_notification";
        else if(s.contains("[radio-source]"))key="last_radio_source";
        else if(s.contains("activation timed out"))key="last_activation_timeout";
        else if(e.important)key="last_"+e.category.name().toLowerCase(Locale.US)+"_warning";
        if(key!=null)milestones.put(key,e.time+" "+(s.length()>512?s.substring(0,512):s));
    }
    private void sync() throws IOException {
        if(normal!=null) { normal.flush(); normal.getFD().sync(); }
        if(errors!=null) { errors.flush(); errors.getFD().sync(); }
        for(FileOutputStream stream:diagnostics.values()){stream.flush();stream.getFD().sync();}
    }
    private void complete(long end,String reason) throws IOException {
        File folder=directory;
        append(new Event(0,end,generation,(generation==0?"INFO CORE idle evidence report finalized: ":"INFO CORE session finalized: ")+reason,false));
        sync();
        normal.close(); normal=null; errors.close(); errors=null;
        closeDiagnostics();
        FileOutputStream out=new FileOutputStream(new File(folder,"summary.txt"),true);
        try {
            out.write(("end_ms="+end+"\nduration_ms="+Math.max(0,end-start)+"\ntermination="+reason+
                "\nqueue_dropped="+lost.getAndSet(0)+"\nsize_dropped="+suppressed+"\n").getBytes("UTF-8"));
            out.write(("first_event_ms="+firstEventAt+"\nlast_event_ms="+lastEventAt+"\nwarning_count="+warningCount+"\nerror_count="+errorCount+"\n").getBytes("UTF-8"));
            for(Map.Entry<SessionLogPolicy.Category,Long> item:eventCounts.entrySet())out.write(("events_"+item.getKey().name().toLowerCase(Locale.US)+"="+item.getValue()+"\n").getBytes("UTF-8"));
            for(Map.Entry<String,String> item:milestones.entrySet()){
                String value=item.getValue();
                String prefix=value.contains(" ERROR ")?"[Error]":value.contains(" WARN ")?"[Warning]":"[Status]";
                out.write((item.getKey()+"="+value+"\n"+prefix+" "+item.getKey()+" "+value+"\n").getBytes("UTF-8"));
            }
            out.write(("\n# Core status messages\n").getBytes("UTF-8"));
            for(String message:coreMessages)out.write((message+"\n").getBytes("UTF-8"));
            if(coreOverflow>0)out.write(("[Warning] Additional Core messages omitted from short summary: "+coreOverflow+"\n").getBytes("UTF-8"));
            out.getFD().sync();
        } finally { out.close(); }
        if(!folder.renameTo(new File(root,currentId))) throw new IOException("session finalization rename failed");
        directory=null;
        requestExport();
        prune(false);
    }
    private void requestExport() {
        synchronized(exportMonitor){exportRequested=true;exportMonitor.notifyAll();}
    }
    private void exportLoop() {
        while(!closed) {
            synchronized(exportMonitor) {
                if(!exportRequested)try{exportMonitor.wait(15000);}catch(InterruptedException e){return;}
                exportRequested=false;
            }
            if(!spoolReady||closed)continue;
            try {
                File dest=exporter.destinationRoot();
                if(dest==null)continue;
                File[] files=root.listFiles();
                if(files==null)continue;
                Arrays.sort(files);
                for(File f:files) {
                    if(closed)break;
                    synchronized(spoolLock) {
                        if(closed)break;
                        if(!f.isDirectory()||!SessionUsbExport.sessionName(f.getName())||new File(f,".exported").isFile())continue;
                        exporting=f;
                    }
                    try {exporter.exportOne(f,dest);exportFailure=null;}
                    catch(Exception e){exportFailure=e.getClass().getSimpleName();break;}
                    finally{synchronized(spoolLock){exporting=null;}}
                }
            } catch(Exception e){exportFailure=e.getClass().getSimpleName();}
        }
    }
    private void closeDiagnostics() {
        for(FileOutputStream stream:diagnostics.values())try{stream.close();}catch(IOException ignored){}
        diagnostics.clear();
    }
    private void abandon() {
        closeDiagnostics();
        try { if(normal!=null) normal.close(); } catch(IOException ignored){}
        try { if(errors!=null) errors.close(); } catch(IOException ignored){}
        normal=null; errors=null; directory=null;
    }
    static void ensureDir(File dir) throws IOException {
        if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cannot create log directory");
    }
    static void writeText(File file,String text) throws IOException {
        FileOutputStream out=new FileOutputStream(file);
        try { out.write(text.getBytes("UTF-8")); out.getFD().sync(); } finally { out.close(); }
    }
    static void recover(File root) throws IOException {
        File[] files=root.listFiles();
        if(files==null) return;
        for(File f:files) if(f.isDirectory() && f.getName().endsWith(".open")
                && SessionUsbExport.sessionName(f.getName().substring(0,f.getName().length()-5))) {
            FileOutputStream out=new FileOutputStream(new File(f,"summary.txt"),true);
            try { out.write("\ntermination=unknown; recovered unfinished session\n".getBytes("UTF-8")); out.getFD().sync(); }
            finally { out.close(); }
            File target=new File(root,f.getName().substring(0,f.getName().length()-5));
            if(target.exists() || !f.renameTo(target)) throw new IOException("recovery rename failed");
        }
    }
    private static boolean startupReport(File file) { return file.getName().contains("_session-0_"); }
    private static final Comparator<File> RETENTION_ORDER=new Comparator<File>(){
        public int compare(File a,File b){
            boolean ae=new File(a,".exported").isFile(),be=new File(b,".exported").isFile();
            if(ae!=be)return ae?-1:1;
            boolean as=startupReport(a),bs=startupReport(b);
            if(as!=bs)return as?-1:1;
            return a.getName().compareTo(b.getName());
        }
    };
    /** Reserve space for an idle report without deleting established-session evidence. */
    private boolean pruneForStartup() throws IOException {
        synchronized(spoolLock) {
            File[] files=root.listFiles();
            if(files==null)return false;
            List<File> startup=new ArrayList<File>();
            int count=0;
            long total=0, establishedBytes=0;
            int establishedCount=0;
            for(File file:files)if(file.isDirectory()&&SessionUsbExport.sessionName(file.getName())){
                count++;
                long bytes=size(file);total+=bytes;
                if(startupReport(file))startup.add(file);
                else {establishedCount++;establishedBytes+=bytes;}
            }
            // No report can fit without deleting established evidence.
            if(establishedCount>=MAX_SESSIONS||establishedBytes>MAX_TOTAL-MAX_SESSION)return false;
            Collections.sort(startup,RETENTION_ORDER);
            while(startup.size()>=MAX_STARTUP_REPORTS||count>=MAX_SESSIONS||total>MAX_TOTAL-MAX_SESSION){
                File victim=null;
                for(File candidate:startup)if(!candidate.equals(exporting)){victim=candidate;break;}
                if(victim==null)return false;
                long bytes=size(victim);delete(victim);startup.remove(victim);total-=bytes;count--;
            }
            return true;
        }
    }
    private void prune(boolean reserve) throws IOException {
        synchronized(spoolLock) {
        File[] files=root.listFiles();
        if(files==null) return;
        List<File> sessions=new ArrayList<File>();
        long size=0;
        for(File f:files) if(f.isDirectory() && SessionUsbExport.sessionName(f.getName())) { sessions.add(f); size+=size(f); }
        Collections.sort(sessions,RETENTION_ORDER);
        // Reserve one full session while a writer may be active.
        while(sessions.size()>(reserve?MAX_SESSIONS-1:MAX_SESSIONS) || size>MAX_TOTAL-(reserve?MAX_SESSION:0)) {
            File f=null;
            for(File candidate:sessions)if(!candidate.equals(exporting)){f=candidate;break;}
            if(f==null)throw new IOException("log retention blocked by export");
            sessions.remove(f); long n=size(f); delete(f); size-=n;
        }
        }
    }
    static long size(File f) {
        if(!f.isDirectory()) return f.length();
        long n=0; File[] children=f.listFiles(); if(children!=null) for(File c:children)n+=size(c); return n;
    }
    static void delete(File f) throws IOException {
        if(f.isDirectory()) { File[] children=f.listFiles(); if(children!=null)for(File c:children)delete(c); }
        if(!f.delete() && f.exists()) throw new IOException("log retention delete failed");
    }
}
