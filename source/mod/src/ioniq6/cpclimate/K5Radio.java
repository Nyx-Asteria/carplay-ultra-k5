package ioniq6.cpclimate;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import hmgapi.hook.ModContext;

/** Stock North American radio handoff. Package confirmed in DL322 260507 report.
 * Never sends generic media keys to CarPlay or guesses OEM tuner transactions. */
final class K5Radio {
    static final String PACKAGE = "com.hkmc.av.app.radiona";
    final Context context;
    final ModContext mod;
    final VsChannel.Log log;
    final Handler main = new Handler(Looper.getMainLooper());
    final Intent launch;
    K5Radio(Context context, ModContext mod, VsChannel.Log log) {
        this.context=context; this.mod=mod; this.log=log;
        Intent found=null;
        if (enabled()) try {
            Intent candidate=context.getPackageManager().getLaunchIntentForPackage(PACKAGE);
            if (candidate!=null && candidate.getComponent()!=null
                    && PACKAGE.equals(candidate.getComponent().getPackageName())
                    && context.getPackageManager().resolveActivity(candidate,0)!=null) found=candidate;
        } catch (Exception e) { log.log("[radio] discovery failed: "+e.getClass().getSimpleName()); }
        launch=found;
        listenMetadata();
        listenSxm();
        log.log("[radio] stock radio launch available="+(launch!=null)+"; FM tuner subject to runtime service and firmware checks");
    }
    private volatile String probeStatus = "Ready";
    private volatile boolean fmActive;
    private volatile long fmGeneration=-1;
    private final RadioActivationTrace activationTrace=new RadioActivationTrace();
    private void activationLog(String event){if(event!=null)log.log("[radio-source] "+event);}
    private Object fmTuner, fmAudio;
    private final FmCatalog catalog=new FmCatalog();
    private final FmMetadata metadata=new FmMetadata();
    private final SxmCatalog sxmCatalog=new SxmCatalog();
    private final SxmLive sxmLive=new SxmLive();
    private static final String SXM_IFACE="com.hkmc.media.sxm65h.ISXM65HService";
    private Object sxmTuner;
    private volatile boolean sxmActive,sxmAvailable;
    private volatile long sxmGeneration=-1;

    private void listenSxm(){
        if(!SxmCatalogBridge.enabled(mod))return;
        try{
            context.registerReceiver(new android.content.BroadcastReceiver(){
                @Override public void onReceive(Context ctx,Intent i){
                    if(!SxmCatalogBridge.enabled(mod)||!CpClimate.sessionActive)return;
                    long g=CpClimate.sessionGeneration,at=i.getLongExtra("received",-1),now=android.os.SystemClock.elapsedRealtime();
                    if(at<CpClimate.sessionStartedElapsed||at>now||now-at>2000)return;
                    if(i.hasExtra("artId")){
                        int id=i.getIntExtra("artId",-1);
                        if(sxmSelected()&&sxmLive.artwork(g,id,sxmCatalog.row(g,id),i.getByteArrayExtra("artwork"),at,now))
                            log.log("[radio-sxm] current channel artwork accepted");
                        return;
                    }
                    if(i.hasExtra("liveId")){
                        if(sxmSelected())sxmLive.receive(g,i.getIntExtra("liveId",-1),i.getIntExtra("liveService",-1),
                                i.getStringExtra("liveName"),i.getStringExtra("liveTitle"),i.getStringExtra("liveArtist"),at,now);
                        return;
                    }
                    int[] ids=i.getIntArrayExtra("ids"),services=i.getIntArrayExtra("services"),
                            subs=i.getIntArrayExtra("subs"),skips=i.getIntArrayExtra("skips");
                    String[] names=i.getStringArrayExtra("names");
                    if(ids==null||ids.length>SxmCatalog.MAX||services==null||subs==null||skips==null||names==null
                            ||services.length!=ids.length||subs.length!=ids.length||skips.length!=ids.length||names.length!=ids.length)return;
                    SxmCatalog.Row[] rows=new SxmCatalog.Row[ids.length];
                    for(int n=0;n<ids.length;n++)rows[n]=new SxmCatalog.Row(ids[n],services[n],subs[n],skips[n],names[n]);
                    if(probeActive(g)&&sxmCatalog.accept(g,at,now,rows))log.log("[radio-sxm] decoded catalog count="+ids.length);
                }
            },new android.content.IntentFilter(SxmCatalogBridge.ACTION),SxmCatalogBridge.PERMISSION,main);
        }catch(Throwable t){log.log("[radio-sxm] receiver withheld: "+t.getClass().getSimpleName());}
    }

    boolean sxmSelected(){return sxmActive&&probeActive(sxmGeneration);}
    private void refreshSxm(java.util.Map<Long,Object> values,long g,int mode,int stream){
        sxmActive=mode==4&&stream==41;sxmGeneration=g;sxmAvailable=false;
        if(!SxmCatalogBridge.enabled(mod))return;
        values.put(4131L,true);values.put(4133L,"");values.put(4134L,java.util.Collections.emptyList());
        sxmCatalog.prepare(g,CpClimate.sessionStartedElapsed);
        try{
            if(sxmTuner==null)sxmTuner=service(serviceName("SXM65H_SERVICE"),SXM_IFACE);
            int id=readInt(sxmTuner,SXM_IFACE,"getLastTunedChannelID");
            if(!probeActive(g))return;
            sxmAvailable=sxmTuner!=null&&id>=0;
            if(!sxmAvailable){sxmTuner=null;sxmLive.channel(g,-1,android.os.SystemClock.elapsedRealtime());return;}
            values.put(4131L,false);
            if(sxmSelected()){
                long now=android.os.SystemClock.elapsedRealtime();
                sxmLive.channel(g,id,now);
                SxmCatalog.Row row=sxmCatalog.row(g,id);
                values.put(4133L,row==null?"":SxmCatalog.identifier(id));
                values.put(4354L,"SXM");values.put(4355L,row==null||row.name.isEmpty()?"SiriusXM":row.name);
                values.put(4356L,"");values.put(4357L,"");values.put(4358L,new byte[0]);values.put(4359L,1L);
                sxmLive.publish(values,g,id,row);
                if(sxmCatalog.request(g,now)){
                    try{
                        java.lang.reflect.Method request=Class.forName(SXM_IFACE).getMethod("requestAllAvailableChannels");
                        if(request.getReturnType()==void.class&&probeActive(g)&&sxmSelected()){
                            request.invoke(sxmTuner);
                            log.log("[radio-sxm] requested decoded OEM channel catalog");
                        }
                    }catch(Throwable t){log.log("[radio-sxm] catalog request unavailable: "+t.getClass().getSimpleName());}
                }
            }else sxmLive.channel(g,-1,android.os.SystemClock.elapsedRealtime());
            values.put(4134L,sxmCatalog.items(g));
        }catch(Throwable t){
            sxmAvailable=false;sxmTuner=null;sxmLive.channel(g,-1,android.os.SystemClock.elapsedRealtime());
            log.log("[radio-sxm] sample unavailable: "+t.getClass().getSimpleName());
        }
    }

    private void listenMetadata(){
        try{
            context.registerReceiver(new android.content.BroadcastReceiver(){
                @Override public void onReceive(Context ctx,Intent i){
                    if(!fmSelected())return;
                    long g=CpClimate.sessionGeneration,f=i.getLongExtra("frequency",-1);
                    long request=tuneRequest.get(),station=stationRequest.get();
                    long at=i.getLongExtra("received",-1),now=android.os.SystemClock.elapsedRealtime();
                    int program=i.getIntExtra("program",-1);
                    if(!metadata.observeProgram(g,f,request,station,program,at,now))return;
                    if(i.getBooleanExtra("clearTags",false))metadata.clearId3(g,f,request,station,program,at,now);
                    int field=i.getIntExtra("field",-1);
                    if(field==0||program==1)metadata.text(g,f,request,station,field,i.getStringExtra("text"),at,now);
                    metadata.artwork(g,f,request,station,i.getStringExtra("file"),i.getByteArrayExtra("artwork"),at,now);
                }
            },new android.content.IntentFilter(RadioMetadata.ACTION),RadioMetadata.PERMISSION,main);
        }catch(Throwable t){log.log("[radio-meta] receiver withheld: "+t.getClass().getSimpleName());}
    }
    private String lastCatalogStatus="";
    private void catalogStatus(String status){
        if(!status.equals(lastCatalogStatus)){lastCatalogStatus=status;log.log("[radio-catalog] "+status);}
    }

    /** DL322 OEM cached BSM list, not a request to start a BSM scan. */
    private java.util.Set<Long> readFmCache(Object tuner)throws Exception{
        Object raw=Class.forName(RADIO_IFACE).getMethod("getRadioAllBsmFreqList").invoke(tuner);
        if(!(raw instanceof java.util.List))throw new IllegalStateException("FM cache type");
        java.util.List<?> entries=(java.util.List<?>)raw;
        if(entries.size()>4096)throw new IllegalStateException("FM cache oversized");
        Class<?> type=Class.forName("com.hkmc.media.RadioAllBsmFreqInfo");
        java.lang.reflect.Field freq=type.getDeclaredField("mBsmFreq");
        java.lang.reflect.Field valid=type.getDeclaredField("mIsBsmValidStaton");
        if(freq.getType()!=int.class||valid.getType()!=boolean.class)throw new IllegalStateException("FM cache fields");
        freq.setAccessible(true);valid.setAccessible(true);
        java.util.Set<Long> result=new java.util.TreeSet<Long>();
        for(Object item:entries)if(type.isInstance(item)&&valid.getBoolean(item)){
            long khz=fmKhz(freq.getInt(item));
            if(FmCatalog.valid(khz))result.add(khz);
        }
        catalogStatus("OEM cached entries="+entries.size()+" valid="+result.size());
        return result;
    }
    private static final String RADIO_IFACE = "com.hkmc.media.IRadioService";

    /** North American OEM FM values are in 10 kHz units. Reject unknown/out-of-band readings. */
    static long fmKhz(int raw) {
        return raw >= 8750 && raw <= 10800 ? raw * 10L : -1L;
    }

    private int readInt(Object proxy, String iface, String method) throws Exception {
        if (proxy == null) return -1;
        java.lang.reflect.Method m = Class.forName(iface).getMethod(method);
        if (m.getReturnType() != int.class) return -1;
        return ((Integer)m.invoke(proxy)).intValue();
    }

    /** Read-only FM state; never change the OEM source merely because CarPlay connects. */
    java.util.Map<Long,Object> refreshFm() {
        java.util.Map<Long,Object> values = new java.util.LinkedHashMap<Long,Object>();
        values.put(4115L, true);
        values.put(4116L, "");
        values.put(4118L,java.util.Collections.emptyList());
        values.put(4354L, "");
        values.put(4355L, "");
        values.put(4356L,"");
        values.put(4357L,"");
        values.put(4358L,new byte[0]);
        values.put(4359L, 0L);
        values.put(4117L, ClimateMap.BLANK);
        final long generation=CpClimate.sessionGeneration;
        final boolean discovery=mod.settingBoolean("fm_discovery",false);
        catalog.prepare(generation,discovery);
        if (!probeActive(generation)) { fmActive = false; fmGeneration=-1; catalog.reset(-1); return values; }
        try {
            if (!"7c99638e39c369c45fab9c485b103cf0".equals(ModContext.md5("/system/framework/automotive.odex"))) { fmActive = false; return values; }
            if (fmTuner == null) fmTuner = service(serviceName("RADIO_SERVICE"), RADIO_IFACE);
            if (fmAudio == null) fmAudio = service(CarAudio.SERVICE, CarAudio.IFACE);
            long khz = fmKhz(readInt(fmTuner, RADIO_IFACE, "getLastFMFrequency"));
            int mode = readInt(fmAudio, CarAudio.IFACE, "getAudioMode");
            int stream = readInt(fmAudio, CarAudio.IFACE, "getCurStreamType");
            // RC4 observed FM mode 2 / stream 38, AM mode 1 / stream 39.
            if (!probeActive(generation)) { fmActive=false; fmGeneration=-1; return values; }
            fmActive = khz > 0 && mode == 2 && stream == 38;
            fmGeneration=generation;
            activationLog(activationTrace.sample(generation,tuneRequest.get(),mode,stream,android.os.SystemClock.elapsedRealtime()));
            long request=tuneRequest.get(),station=stationRequest.get();
            metadata.station(generation,fmActive?khz:-1,request,station,android.os.SystemClock.elapsedRealtime());
            if (fmActive) {
                values.put(4117L, khz);
                values.put(4354L, "FM");
                values.put(4355L, String.format(java.util.Locale.US, "%.1f MHz", khz / 1000.0));
                metadata.publish(values,generation,khz,request,station);
                values.put(4359L, 1L);
            }
            // Advertise an available FM source even before it is selected.
            // The command path still checks active source ownership before tuning.
            values.put(4115L, !(fmTuner != null && fmAudio != null && khz > 0));
            values.put(4116L, fmActive ? Long.toString(khz) : "");
            refreshSxm(values,generation,mode,stream);
            if(discovery){
                if(fmActive)catalog.observe(khz,metadata.name());
                if(fmTuner!=null&&catalog.shouldPoll(android.os.SystemClock.elapsedRealtime())){
                    try{
                        java.util.Set<Long> result=readFmCache(fmTuner);
                        if(probeActive(generation))catalog.update(result);
                    }catch(Throwable e){catalogStatus("OEM cache unavailable: "+e.getClass().getSimpleName());}
                }
                if(probeActive(generation))values.put(4118L,catalog.items());
            }
        } catch (Throwable t) {
            fmActive = false; fmGeneration=-1; fmTuner = null; fmAudio = null;
            sxmActive=false;sxmAvailable=false;sxmGeneration=-1;sxmTuner=null;
            metadata.station(-1,-1,-1,-1,android.os.SystemClock.elapsedRealtime());
            activationLog(activationTrace.sample(generation,tuneRequest.get(),-1,-1,android.os.SystemClock.elapsedRealtime()));
        }
        return values;
    }

    /** Bounded worker; no unbounded queue of tuner changes after a blocked Binder. */
    private final java.util.concurrent.ThreadPoolExecutor fmCommands =
            new java.util.concurrent.ThreadPoolExecutor(1,1,0L,java.util.concurrent.TimeUnit.MILLISECONDS,
                    new java.util.concurrent.ArrayBlockingQueue<Runnable>(16));
    private boolean enqueue(Runnable work) {
        try { fmCommands.execute(work); return true; }
        catch (java.util.concurrent.RejectedExecutionException e) {
            log.log("[radio] command queue full; request withheld"); return false;
        }
    }
    private final java.util.concurrent.atomic.AtomicLong tuneRequest=new java.util.concurrent.atomic.AtomicLong();
    private final java.util.concurrent.atomic.AtomicLong stationRequest=new java.util.concurrent.atomic.AtomicLong();
    private final RadioSourceRequest sourceRequest=new RadioSourceRequest();

    static boolean currentRadioRequest(long request,long station,long activeRequest,long activeStation) {
        return request==activeRequest && station==activeStation;
    }
    private boolean current(long generation,long request,long station) {
        return probeActive(generation) && currentRadioRequest(request,station,tuneRequest.get(),stationRequest.get());
    }
    private boolean ownsFm(Object audio) throws Exception {
        return readInt(audio,CarAudio.IFACE,"getAudioMode")==2
                && readInt(audio,CarAudio.IFACE,"getCurStreamType")==38;
    }
    private boolean validFm(long khz) {
        return FmCatalog.valid(khz);
    }

    synchronized void cancelPendingTune() {
        tuneRequest.incrementAndGet(); stationRequest.incrementAndGet(); sourceRequest.clear();
    }

    synchronized boolean seekFm(final boolean up) {
        final long generation=CpClimate.sessionGeneration;
        if(!probeActive(generation)||!fmSelected())return false;
        final long request=tuneRequest.incrementAndGet(),station=stationRequest.incrementAndGet();
        sourceRequest.clear();
        return enqueue(new Runnable(){public void run(){
            if(!current(generation,request,station))return;
            try{
                Object audio=service(CarAudio.SERVICE,CarAudio.IFACE);
                if(!ownsFm(audio))return;
                Object tuner=service(serviceName("RADIO_SERVICE"),RADIO_IFACE);
                if(tuner==null||!current(generation,request,station))return;
                java.lang.reflect.Method method=Class.forName(RADIO_IFACE).getMethod(up?"seekUp":"seekDown");
                if(method.getReturnType()!=void.class||!ownsFm(audio)||!current(generation,request,station))return;
                method.invoke(tuner);
                log.log("[radio] FM seek "+(up?"up":"down")+" dispatched");
            }catch(Throwable t){log.log("[radio] FM seek failed: "+t.getClass().getSimpleName());}
        }});
    }

    synchronized boolean tuneFm(final long khz) {
        final long generation=CpClimate.sessionGeneration;
        if(!validFm(khz)||!probeActive(generation)||!fmSelected())return false;
        final long request=tuneRequest.incrementAndGet(),station=stationRequest.incrementAndGet();
        sourceRequest.clear();
        return tuneFm(khz,generation,request,station);
    }
    private boolean tuneFm(final long khz,final long generation,final long request,final long station) {
        if(!validFm(khz)||!current(generation,request,station)||!fmSelected())return false;
        return enqueue(new Runnable(){public void run(){
            if(!current(generation,request,station))return;
            try{
                Object audio=service(CarAudio.SERVICE,CarAudio.IFACE);
                if(!ownsFm(audio))return;
                Object tuner=service(serviceName("RADIO_SERVICE"),RADIO_IFACE);
                if(tuner==null||!current(generation,request,station))return;
                java.lang.reflect.Method method=Class.forName(RADIO_IFACE).getMethod(
                        "directTune",int.class,boolean.class,int.class,int.class);
                if(method.getReturnType()!=boolean.class||!ownsFm(audio)||!current(generation,request,station))return;
                Object result=method.invoke(tuner,(int)(khz/10),false,0,0);
                log.log("[radio] FM tune "+khz+" kHz accepted="+result);
            }catch(Throwable t){log.log("[radio] FM tune failed: "+t.getClass().getSimpleName());}
        }});
    }

    /** Preserve explicit OEM mode selection; do not activate on connect.
     * Separate source/station tokens let duplicate source selections coalesce
     * while the latest requested station wins. */
    synchronized boolean selectAndTuneFm(final long khz) {
        final long generation=CpClimate.sessionGeneration;
        if(!validFm(khz)||!probeActive(generation))return false;
        final long station=stationRequest.incrementAndGet();
        long now=android.os.SystemClock.elapsedRealtime();
        long active=tuneRequest.get();
        boolean pending=sourceRequest.matches(generation,active,2,now);
        final long request=pending?active:tuneRequest.incrementAndGet();
        if(fmSelected())return tuneFm(khz,generation,request,station);
        if(!pending&&!selectFm(generation,request))return false;
        boolean posted=main.postDelayed(new Runnable(){public void run(){
            if(!current(generation,request,station))return;
            if(!sourceRequest.matches(generation,request,2,android.os.SystemClock.elapsedRealtime())){
                log.log("[radio] pending FM tune expired or canceled");return;
            }
            if(fmSelected()){tuneFm(khz,generation,request,station);return;}
            main.postDelayed(this,250);
        }},250);
        if(!posted)sourceRequest.clearIf(generation,request);
        return posted;
    }

    synchronized boolean selectFm() { return selectExplicit(CpClimate.sessionGeneration,2); }
    synchronized boolean selectSxm(long generation) { return selectExplicit(generation,13); }
    private boolean sxmReady(long generation) {
        return probeActive(generation)&&SxmCatalogBridge.enabled(mod)&&sxmAvailable&&sxmGeneration==generation;
    }
    private boolean selectExplicit(long generation,int target) {
        if(!probeActive(generation)||(target==13&&!sxmReady(generation)))return false;
        long active=tuneRequest.get();
        if(sourceRequest.matches(generation,active,target,android.os.SystemClock.elapsedRealtime()))return true;
        long request=tuneRequest.incrementAndGet();
        stationRequest.incrementAndGet();
        sourceRequest.clear();
        return (target==2?fmSelected():sxmSelected())||selectMode(generation,request,target);
    }
    private boolean selectFm(final long generation,final long request) {
        return selectMode(generation,request,2);
    }
    private boolean selectMode(final long generation,final long request,final int target) {
        if(!probeActive(generation)||(target!=2&&target!=13)||(target==13&&!sxmReady(generation)))return false;
        sourceRequest.begin(generation,request,target,android.os.SystemClock.elapsedRealtime());
        boolean queued=enqueue(new Runnable(){public void run(){
            if(!pending(generation,request,target)){sourceRequest.clearIf(generation,request);return;}
            try{
                if(!"7c99638e39c369c45fab9c485b103cf0".equals(ModContext.md5("/system/framework/automotive.odex"))){
                    sourceRequest.clearIf(generation,request);return;
                }
                if(!main.post(new Runnable(){public void run(){
                    if(!pending(generation,request,target)){sourceRequest.clearIf(generation,request);return;}
                    try{
                        Class<?> type=Class.forName("com.hkmc.mode.ModeManager");
                        java.lang.reflect.Method change=type.getMethod("changeMode",Integer.class);
                        if(change.getReturnType()!=boolean.class){sourceRequest.clearIf(generation,request);return;}
                        Object manager=type.getConstructor(Context.class).newInstance(context);
                        if(!pending(generation,request,target)){sourceRequest.clearIf(generation,request);return;}
                        activationLog(activationTrace.begin(generation,request,target,android.os.SystemClock.elapsedRealtime()));
                        Object result=change.invoke(manager,Integer.valueOf(target));
                        activationLog(activationTrace.result(generation,request,Boolean.TRUE.equals(result),android.os.SystemClock.elapsedRealtime()));
                        if(!Boolean.TRUE.equals(result))sourceRequest.clearIf(generation,request);
                    }catch(Throwable t){
                        sourceRequest.clearIf(generation,request);
                        log.log("[radio] mode "+target+" selection failed: "+t.getClass().getSimpleName());
                    }
                }}))sourceRequest.clearIf(generation,request);
            }catch(Throwable t){sourceRequest.clearIf(generation,request);}
        }});
        if(!queued)sourceRequest.clearIf(generation,request);
        return queued;
    }
    private boolean pending(long generation,long request,int target) {
        return probeActive(generation)&&request==tuneRequest.get()
                &&(target!=13||sxmReady(generation))
                &&sourceRequest.matches(generation,request,target,android.os.SystemClock.elapsedRealtime());
    }

    /** Only identifiers actually emitted from the current decoded catalog
     * can be tuned. Numeric display-channel guesses are never accepted. */
    synchronized boolean tuneSxm(String identifier,final long generation){
        final int id=SxmCatalog.parse(identifier);
        final SxmCatalog.Row row=sxmCatalog.row(generation,id);
        if(!sxmReady(generation)||row==null)return false;
        final long station=stationRequest.incrementAndGet();
        long active=tuneRequest.get();
        boolean waiting=sourceRequest.matches(generation,active,13,android.os.SystemClock.elapsedRealtime());
        final long request=waiting?active:tuneRequest.incrementAndGet();
        if(sxmSelected())return queueSxmTune(generation,request,station,row);
        if(!waiting&&!selectMode(generation,request,13))return false;
        boolean posted=main.postDelayed(new Runnable(){public void run(){
            if(!current(generation,request,station)||!sxmReady(generation))return;
            if(!sourceRequest.matches(generation,request,13,android.os.SystemClock.elapsedRealtime())){
                log.log("[radio-sxm] activation expired; pending tune discarded");return;
            }
            if(sxmSelected()){queueSxmTune(generation,request,station,row);return;}
            main.postDelayed(this,250);
        }},250);
        if(!posted)sourceRequest.clearIf(generation,request);
        return posted;
    }
    private boolean ownsSxm(Object audio)throws Exception{
        return readInt(audio,CarAudio.IFACE,"getAudioMode")==4&&readInt(audio,CarAudio.IFACE,"getCurStreamType")==41;
    }
    private int channelFlag(Object tuner,String name,int id)throws Exception{
        java.lang.reflect.Method method=Class.forName(SXM_IFACE).getMethod(name,int.class);
        if(tuner==null||method.getReturnType()!=int.class)return -1;
        return ((Integer)method.invoke(tuner,id)).intValue();
    }
    private boolean sxmRequestCurrent(long generation,long request,long station,SxmCatalog.Row row){
        return current(generation,request,station)&&sxmReady(generation)
                &&sxmCatalog.authorizes(generation,row);
    }
    private boolean queueSxmTune(final long generation,final long request,final long station,final SxmCatalog.Row row){
        if(!sxmRequestCurrent(generation,request,station,row)||!sxmSelected())return false;
        return enqueue(new Runnable(){public void run(){
            try{
                if(!sxmRequestCurrent(generation,request,station,row))return;
                Object audio=service(CarAudio.SERVICE,CarAudio.IFACE);
                Object tuner=service(serviceName("SXM65H_SERVICE"),SXM_IFACE);
                if(tuner==null||!ownsSxm(audio))return;
                java.lang.reflect.Method tune=Class.forName(SXM_IFACE).getMethod("tuneDirect",int.class,boolean.class);
                if(tune.getReturnType()!=int.class)return;
                if(!sxmRequestCurrent(generation,request,station,row))return;
                int subscribed=channelFlag(tuner,"isChannelSubscribed",row.id);
                int skipped=channelFlag(tuner,"isChannelSkipped",row.id);
                int locked=channelFlag(tuner,"isChannelLocked",row.id);
                if(!SxmCatalog.liveAuthorized(subscribed,skipped,locked)){
                    log.log("[radio-sxm] requested ID withheld by live eligibility checks");return;
                }
                if(!ownsSxm(audio)||!sxmRequestCurrent(generation,request,station,row))return;
                Object result=tune.invoke(tuner,row.id,false);
                log.log("[radio-sxm] native tune opaqueID="+row.id+" serviceID="+row.service+" result="+result+"; awaiting OEM feedback");
            }catch(Throwable t){log.log("[radio-sxm] tune failed: "+t.getClass().getSimpleName());}
        }});
    }

    boolean fmSelected() { return fmActive && probeActive(fmGeneration); }

    String diagnosticStatus() { return probeStatus; }
    private boolean probing;
    /** Explicit, bounded diagnostic run. Poll only known read-only primitive getters.
     * No manager construction, listener registration, tuning or source changes. */
    private synchronized void startProbe() {
        if (probing || !enabled()) return;
        probing = true;
        probeStatus = "Collecting (2 min)";
        final long generation = CpClimate.sessionGeneration;
        Thread worker = new Thread(new Runnable() {
            public void run() {
                try { probeTuner(generation); }
                finally { synchronized (K5Radio.this) { probing = false; probeStatus = "Finished — see log"; } }
            }
        }, "k5-radio-probe");
        worker.setDaemon(true);
        worker.start();
    }
    private boolean probeActive(long generation) {
        return enabled() && CpClimate.sessionActive && generation == CpClimate.sessionGeneration;
    }
    private Object service(String name, String ifaceName) throws Exception {
        android.os.IBinder binder = CarClimate.service(name);
        if (binder == null || !ifaceName.equals(binder.getInterfaceDescriptor())) return null;
        Class<?> iface = Class.forName(ifaceName);
        Object proxy = Class.forName(ifaceName + "$Stub")
                .getMethod("asInterface", android.os.IBinder.class).invoke(null, binder);
        return iface.isInstance(proxy) ? proxy : null;
    }
    private String serviceName(String fieldName) throws Exception {
        java.lang.reflect.Field field = Class.forName("com.hkmc.Service").getDeclaredField(fieldName);
        field.setAccessible(true);
        Object value = field.get(null);
        if (!(value instanceof String) || ((String)value).length() == 0)
            throw new IllegalStateException("invalid service name");
        return (String)value;
    }
    private void collect(String label, Object proxy, String ifaceName, String[] getters,
                         java.util.Map<String,String> previous) {
        if (proxy == null) return;
        for (String getter : getters) {
            String key = label + "." + getter;
            String value;
            try {
                java.lang.reflect.Method method = Class.forName(ifaceName).getMethod(getter);
                Class<?> type = method.getReturnType();
                if (type != int.class && type != boolean.class) continue;
                value = String.valueOf(method.invoke(proxy));
            } catch (Throwable t) { value = "unavailable:" + t.getClass().getSimpleName(); }
            if (!value.equals(previous.put(key, value))) log.log("[radio-probe] " + key + " raw=" + value);
        }
    }
    private void probeTuner(long generation) {
        if (!probeActive(generation)) return;
        try {
            if (!"7c99638e39c369c45fab9c485b103cf0".equals(ModContext.md5("/system/framework/automotive.odex"))) {
                log.log("[radio-probe] unknown framework; withheld");
                return;
            }
            String radio = "com.hkmc.media.IRadioService";
            String sxm = "com.hkmc.media.sxm65h.ISXM65HService";
            String modeIface = "com.hkmc.mode.IModeManager";
            Object tuner = null, audio = null, satellite = null, mode = null;
            java.util.Map<String,String> previous = new java.util.HashMap<String,String>();
            long deadline = android.os.SystemClock.elapsedRealtime() + 120000L;
            log.log("[radio-probe] start: 120 seconds, change stock bands/stations manually");
            while (probeActive(generation) && android.os.SystemClock.elapsedRealtime() < deadline) {
                try { if (tuner == null) tuner = service(serviceName("RADIO_SERVICE"), radio); }
                catch (Throwable ignored) {}
                try { if (audio == null) audio = service(CarAudio.SERVICE, CarAudio.IFACE); }
                catch (Throwable ignored) {}
                try { if (satellite == null) satellite = service(serviceName("SXM65H_SERVICE"), sxm); }
                catch (Throwable ignored) {}
                try { if (mode == null) mode = service("com.hkmc.micom.mode", modeIface); }
                catch (Throwable ignored) {}
                String availability = "radio=" + (tuner != null) + " audio=" + (audio != null) + " sxm=" + (satellite != null) + " mode=" + (mode != null);
                if (!availability.equals(previous.put("availability", availability))) log.log("[radio-probe] " + availability);
                collect("radio", tuner, radio, new String[]{"getLastFMFrequency", "getLastFM2Frequency",
                        "getLastAMFrequency", "getTuningValue", "getLastPresetNumber"}, previous);
                collect("audio", audio, CarAudio.IFACE, new String[]{"getAudioMode", "getCurStreamType"}, previous);
                collect("mode", mode, modeIface, new String[]{"getCurrentMode", "getCurrentReadyMode",
                        "getLastRadioMode", "isAvailableCurrentMode", "isChangeModeScheduled"}, previous);
                collect("sxm", satellite, sxm, new String[]{"getLastTunedChannelID"}, previous);
                Thread.sleep(1500);
            }
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        catch (Throwable t) { log.log("[radio-probe] discovery unavailable: " + t.getClass().getSimpleName()); }
        finally { log.log("[radio-probe] finished"); }
    }
    boolean enabled() { return mod.enabled() && mod.settingBoolean("k5_integration", true); }
    boolean available() { return launch!=null; }
    void describe(VehiclePage page) {
        page.sectionName("radio","Radio");
        page.tile("radio","radio");
        page.button("radio","radio.open","Open Kia radio","radio");
        page.line("radio","radio.status","Diagnostics status","radio");
        page.button("radio","radio.diagnostics","Collect radio diagnostics (2 min)","radio");
    }
    void pressed(String id) {
        if ("radio.diagnostics".equals(id)) { if (CpClimate.sessionActive) startProbe(); return; }
        if (!"radio.open".equals(id) || !available() || !enabled() || !CpClimate.sessionActive) return;
        final long generation=CpClimate.sessionGeneration;
        main.post(new Runnable() { public void run() {
            if (!enabled() || !CpClimate.sessionActive || generation!=CpClimate.sessionGeneration) return;
            try {
                context.startActivity(new Intent(launch).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                log.log("[radio] stock radio opened by explicit request");
            } catch (Exception e) { log.log("[radio] launch failed: "+e.getClass().getSimpleName()); }
        }});
    }
}
