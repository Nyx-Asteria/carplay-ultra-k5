package ioniq6.cpclimate;

import hmgapi.hook.LoadedApp;
import hmgapi.hook.MethodHook;
import hmgapi.hook.ModContext;
import hmgapi.hook.ModEntry;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * CarPlay climate, milestone 1: DiPO tells the iPhone it speaks the vehicle state protocol
 * (the recipe adds vehicleStateProtocolInfo and displayPanels to /info and echoes the
 * feature in the SETUP reply) and logs the phone's SETUP requests, to see whether it then
 * asks for the vehicle state data streams. M2 accepts those streams (VsChannel); M3 answers
 * them as LIVI does (VehicleState). M4 puts the car's own climate on CarPlay both ways
 * (CarClimate): the car's state mirrored to the phone, the phone's changes sent to the car.
 *
 * Based on LIVI by Lasse Heitgres (https://github.com/f-io/LIVI).
 */
public final class CpClimate extends ModEntry {
    static final String DIPO = "com.daudio.app.dipo";
    private boolean targetVerified;
    private boolean themePreflight;
    private final ThemeContribution theme = new ThemeContribution();

    @Override
    public void zygoteInit(ModContext m) {
        String product = property("ro.product.device");
        boolean model = "wp_daudioplus_dl322_us".equals(product);
        // Exact firmware is enforced by the manifest and stock binary fingerprints below.
        boolean core = fingerprint(m, "CarPlayCore", "/system/lib/libCarPlayCore.so", "d3a47296437df56fb1ffc7ac3dfca4cb");
        boolean identity = fingerprint(m, "iAP2", "/system/lib/libiap2session.so", "fc7cb675b46a44bd893a1edc054c5e71");
        boolean dipo = fingerprint(m, "DiPO", "/system/app/HKMC_DiPO.odex", "edc6f75f5ccf79b63dc85a0902b63d91");
        targetVerified = model && core && identity && dipo;
        m.log("[preflight] target=" + model + " core=" + core + " identity=" + identity + " dipo=" + dipo + " ready=" + targetVerified);
        themePreflight = UltraProfile.wantsIdentity(targetVerified, m.enabled(),
                m.settingBoolean("ultra_theme", true), m.settingBoolean("ultra_sidebars", true))
                && theme.available(m);
        m.log("[theme] boot preflight=" + themePreflight);
        // One mapped loader observer; radio metadata must work even with volume disabled.
        if (targetVerified && (VolumePanel.requested(m) || m.settingBoolean("k5_integration",true))) VolumePanel.zygote(m);
    }

    private static String property(String key) {
        try {
            return (String) Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, key);
        } catch (Exception e) { return ""; }
    }

    private static boolean fingerprint(ModContext m, String name, String path, String expected) {
        String actual = ModContext.md5(path);
        boolean match = expected.equals(actual);
        m.log("[preflight] " + name + " md5=" + actual + " match=" + match);
        return match;
    }

    static ModContext mod;
    static volatile long sessionGeneration;
    private static volatile NcpuDiagnostics diagnostics;
    static volatile long sessionStartedElapsed=-1;
    static volatile boolean sessionActive;
    private static final ProjectionLifecycle lifecycle=new ProjectionLifecycle();
    static CarPlayMedia media;
    public static boolean videoAllowed() { return VideoUi.enabled && sessionActive && ParkedVideo.allowed(); }

    /** files/cpc-vspi.bplist: VehicleState.vspi for the native /info hook (removed if it can't be built) */
    static boolean writeVspi(File dir, VsChannel.Log log) {
        File to = new File(dir, "cpc-vspi.bplist"), tmp = new File(dir, "cpc-vspi.bplist.tmp");
        try {
            byte[] b = new VehicleState(new VsChannel.Log() {
                @Override
                public void log(String m) {
                }
            }).vspi();
            java.io.FileOutputStream out = new java.io.FileOutputStream(tmp);
            try {
                out.write(b);
            } finally {
                out.close();
            }
            if (!tmp.renameTo(to)) throw new java.io.IOException("rename failed");
            log.log("vehicleStateProtocolInfo for /info written (" + b.length + " bytes, accessory versions " + VehicleState.changedVersions + ")");
            return true;
        } catch (Throwable t) {
            to.delete();
            tmp.delete();
            log.log("vehicleStateProtocolInfo for /info not written: " + t);
            return false;
        }
    }

    @Override
    public void appLoaded(ModContext m, LoadedApp app) {
        if ("com.tcc.iap2server".equals(app.packageName)) {
            if (themePreflight && UltraProfile.wantsIdentity(targetVerified, m.enabled(),
                    m.settingBoolean("ultra_theme", true), m.settingBoolean("ultra_sidebars", true))) {
                theme.register(m);
            } else m.log("[theme] iAP2 contribution withheld by boot preflight/settings");
            return;
        }
        if (K5Radio.PACKAGE.equals(app.packageName)) {
            if(targetVerified&&app.context!=null&&SxmCatalogBridge.enabled(m)) SxmCatalogBridge.install(m,app.context);
            return;
        }
        if (!DIPO.equals(app.packageName)) return;
        m.log("[climate] startup target=" + targetVerified + " enabled=" + m.settingBoolean("k5_integration", true));
        if (!targetVerified) return;
        boolean climate = m.settingBoolean("k5_integration", true);
        boolean volume = VolumePanel.requested(m);
        boolean any = climate || volume || m.settingBoolean("parked_video", false) || m.settingBoolean("ultra_theme", true);
        if (!any) { m.log("[runtime] all CPUL features off; disable CPUL itself to use standalone PPS CarPlay scaling"); return; }
        mod = m;
        File dir = app.context != null ? app.context.getFilesDir() : new File("/data/data/" + DIPO + "/files");
        ClimateMap.loadSetpoints(new File(dir, "cpc-setpoints"));
        final NcpuDiagnostics diagnostic=new NcpuDiagnostics(m,dir);
        diagnostics=diagnostic;
        diagnostic.lifecycle("verified DiPO startup");
        writeFlag(dir,"cpc-diagnostic",diagnostic.captureEnabled(),"native diagnostic capture");
        diagnostic.startNative();
        {
            // RC7 sidebar pairing on the RC5 core; no new theme features.
            UltraProfile profile = UltraProfile.select(targetVerified, m.enabled(),
                    m.settingBoolean("ultra_theme", true), m.settingBoolean("ultra_sidebars", true),
                    themePreflight, m.settingBoolean("ultra_ui_sync", false));
            boolean cluster = profile.mode != 0;
            boolean uiSync = profile.sync;
            m.log("[theme] mode=" + profile.mode + " identityPreflight=" + themePreflight
                    + " uiSync=" + uiSync + " (provider native activation unverified)");
            writeDelegatedScale(dir, m);
            writeDock(dir, "1");
            if (!profile.publish(dir)) {
                m.log("[native] Ultra profile publication failed; patch withheld");
                return;
            }
            boolean iapBridge = false, iap = false;
            writeFlag(dir, "cpc-iap", false, "iAPChannel");
            VehicleState.variant = profile.mode != 0 ? "DBX" : "";
            m.log("vehicle variant " + (VehicleState.variant.isEmpty() ? "none" : VehicleState.variant));
            // bit 1 = videoPlayback (the phone's AirPlay video while parked), bit 2 = hevc; both only when the phone offers them
            // Stage 2 is not validated: do not offer video even if an old setting is saved.
            int extraBits = m.settingBoolean("parked_video", false) && app.context != null ? 1 : 0;
            if (extraBits != 0) {
                ParkedVideo park = new ParkedVideo(m);
                if (!park.available()) { m.log("[video] Park getter missing; video withheld"); extraBits = 0; }
                else {
                    boolean sound = m.settingBoolean("video_audio", false);
                    writeNumber(dir, "cpc-video-nosound", sound ? 0 : 1, "video: picture only");
                    m.log("[video-audio] local player audio requested=" + sound + "; stock projection route untouched");
                    writeNumber(dir, "cpc-video-nopicture", 0, "video: picture enabled");
                    new VideoMessages(new VsChannel.Log() { public void log(String s) { m.log("[video] " + s); } });
                    if (!VideoMessages.startEngine(app.context)) {
                        m.log("[video] engine unavailable; feature withheld");
                        extraBits = 0;
                    } else { park.start(); m.log("[video] engine initialized; Park confirmation required"); }
                }
            }
            writeNumber(dir, "cpc-xenable", extraBits, extraBits != 0 ? "SETUP extra features: videoPlayback" : "SETUP extra features off");
            writeNumber(dir, "cpc-hid", 0, "LIVI input devices in /info");   // on, iOS drew a knob-focus box
            m.log("[native] requesting CarPlayCore recipe; application result is reported by HMG-API");

            // M2: the vehicle state data streams the native SETUP handler sends the phone to;
            // M3: answered from one VehicleState the two lanes share
            VsChannel.Log log = diagnostic;
            VehicleState[] state = new VehicleState[1];
            VsChannel[] lanes = new VsChannel[2];
            for (int lane = 0; lane < 2; lane++) lanes[lane] = new VsChannel(lane, dir, log, state, lanes);
            if(diagnostic.captureEnabled())new ProjectionObservation(app.context,diagnostic,lanes).start();

            // M4: the car's climate on CarPlay both ways (CarClimate reads it and sends the phone's changes)
            CarClimate.configureTestSwitches(m);
            CarClimate.rearDefrost = true;
            // the ambient light test (off): one shared, writable setting in CarPlay's car settings whose value is a #RRGGBB
            // that is sent to the car's mood light; see VehicleState.withAmbientTest and CarClimate.writeAmbient
            VehicleState.ambientTest = CarClimate.ambientTest = false;
            VehicleState.sxmSchemaTest = m.settingBoolean("k5_integration", true)
                    && m.settingBoolean("sxm_schema_test", false);
            // the extra seat and wheel controls (off): rear seat heat, front seat ventilation, steering wheel heater
            VehicleState.extras = ClimateMap.extras = climate;
            VehicleState.climateEnabled = climate;
            VehicleState.volumeEnabled = volume;
            // A: ventilation as separate SeatFan services; B: as the seats' own cooling levels, plus a rear zone
            // the driver card has room for three buttons: AUTO, vent position, seat (2026-11-10: more were drawn on top
            // of each other). The wheel heater and the per-seat power are off unless turned on.
            VehicleState.wheelHeater = climate && CarClimate.wheelAvailable();
            m.log("[wheel] OEM methods available=" + VehicleState.wheelHeater);
            VehicleState.zonePower = false;
            VehicleState.rearZone = false;
            ClimateMap.blankWhenOff = true;
            VehicleState.ventCard = "driver";
            VehicleState.coolingMin = -3;
            String layout = "a"; // upstream separate SeatFan services for front ventilation
            VehicleState.coolingLayout = "b".equals(layout) || "c".equals(layout) || "d".equals(layout);
            VehicleState.rowRear = "c".equals(layout);
            VehicleState.twoRear = "d".equals(layout);
            // /info's copy of the car (the phone builds its car from it): cp-climate's description, not LIVI's
            K5Vehicle vehicle = null;
            if (app.context != null && (m.settingBoolean("k5_integration", true))) {
                vehicle = new K5Vehicle(app.context, m, state, lanes, log);
                VehicleState.vehiclePage = vehicle.page;
            } else { VehicleState.vehiclePage = null; m.log("[vehicle] page disabled or context unavailable"); }
            if (!writeVspi(dir, log)) { m.log("[native] dynamic schema unavailable; patch withheld"); return; }
            diagnostic.lifecycle("dynamic schema written; native recipe requested");
            m.nativePatch(app, "libCarPlayCore.so");
            m.log("[climate] profile=K5 front heat/vent -3..3, rear seats=false, ambient=false");
            CarClimate car = climate ? new CarClimate(state, lanes, log) : null;
            VsChannel.car = car;
            for (VsChannel ch : lanes) ch.start();
            if (car != null) car.start();
            if (vehicle != null) vehicle.start();
            if (volume) {
                CarAudio audio = new CarAudio(state, lanes, log, m);
                CarAudio.instance = audio;
                audio.listen(app.context);
                audio.start();
            } else { CarAudio.instance = null; m.log("[audio] CarPlay volume panel disabled"); }
            if (m.settingBoolean("k5_integration", true)) {
                final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
                media = new CarPlayMedia(new CarPlayMedia.Later() {
                    public void post(Runnable action, long delayMs) { handler.postDelayed(action, delayMs); }
                }, log, m);
                final K5Radio radio = vehicle == null ? null : vehicle.radio;
                VehicleState.mediaControls = new VehicleState.Controls() {
                    public void pressed(VehicleState owner,String name, Object value) {
                        if(!SessionCommandQueue.current(owner,state))return;
                        long generation=owner.connectionEpoch.generation;
                        // LIVI controlRequest parameters: frequency (integer kHz),
                        // identifier (decimal kHz string), optional sourceIdentifier.
                        if ("tuneToFrequency".equals(name) || "tuneToIdentifier".equals(name)) {
                            if (radio == null || !(value instanceof java.util.Map)) return;
                            java.util.Map<?,?> params = (java.util.Map<?,?>) value;
                            Object source = params.get("sourceIdentifier");
                            if("SXM".equals(source)||(source==null&&radio.sxmSelected())){
                                if("tuneToIdentifier".equals(name)&&params.get("identifier") instanceof String) {
                                    if(!radio.tuneSxm((String)params.get("identifier"),generation))
                                        log.log("[radio-sxm] tune refused: unknown identifier or unavailable catalog");
                                }
                                return;
                            }
                            if (source != null && !"FM".equals(source)) return;
                            Long khz = null;
                            if ("tuneToFrequency".equals(name)) khz = OpackCodec.asLong(params.get("frequency"));
                            else if (params.get("identifier") instanceof String) {
                                try { khz = Long.valueOf((String)params.get("identifier")); }
                                catch (NumberFormatException ignored) {}
                            }
                            if (khz == null || !("FM".equals(source) ? radio.selectAndTuneFm(khz,generation) : radio.tuneFm(khz,generation)))
                                log.log("[radio] tune refused: invalid frequency or inactive FM");
                            return;
                        }
                        if ("changeMediaSource".equals(name)) {
                            if (radio == null || !(value instanceof java.util.Map)) return;
                            Object source = ((java.util.Map<?,?>) value).get("identifier");
                            if ("FM".equals(source)) {
                                if (!radio.selectFm(generation)) log.log("[radio] FM selection refused");
                            } else if ("SXM".equals(source)) {
                                if(!radio.selectSxm(generation))log.log("[radio-sxm] source selection refused");
                            } else {
                                radio.cancelPendingTune(generation);
                                log.log("[radio] unsupported source selection");
                            }
                            return;
                        }
                        // Native satellite audio must never forward keys to phone media.
                        if (radio != null && radio.sxmSelected()) return;
                        if (radio != null && radio.fmSelected()) {
                            if ("nextItem".equals(name)) { radio.seekFm(true,generation); return; }
                            if ("previousItem".equals(name)) { radio.seekFm(false,generation); return; }
                            // FM playback controls must not accidentally control the phone.
                            return;
                        }
                        media.pressed(owner,name, value);
                    }
                };
                m.log("[media] manual controls ready; no autoplay");
            }
            m.log("[climate] reader and both vehicle-state lanes started");
            // the Ultra experiment: the virtual cluster's video goes here and is thrown away
            if (cluster) new ClusterSink(log).start();
            if ((extraBits & 1) != 0) new ClusterSink(log, 7134, "videoPlayback").start();
            if ((extraBits & 1) != 0) VideoMessages.instance.start();
            // video stage 1: requestUI("videoplayback:") kept from DiPO (no jump to the launcher), screen borrowed as LIVI does
            VideoUi.out = log;
            VideoUi.enabled = (extraBits & 1) != 0;
            // the iAPChannel experiment, stage A: the phone's iAP stream is decrypted and logged only
            if (iap) {
                IapBridge.out = log;
                IapBridge.loader = app.classLoader;
                new IapChannel(dir, log, iapBridge).start();
            }
            // the uiSync experiment: the theme's layout/palette channel, answered by UiSync
            // Bootstrap the known Modular layout; palette selection is still subject to asset verification.
            if (uiSync) new UiSyncChannel(dir, log, UiSync.layout("Modular")).start();
        }
        MethodHook copy = new MethodHook() {
            @Override
            protected void afterHookedMethod(Param p) {
                synchronized(lifecycle){
                    if(!sessionActive||!lifecycle.end(p.thisObject)){
                        diagnostic.lifecycle("DiPO finalization ignored; inactive or different service");
                        return;
                    }
                    // Capture only the raw callback argument. It is not established
                    // as a teardown reason or unique session identifier.
                    diagnostic.owned(VsChannel.currentEpoch(),"[projection-lifecycle] finalization raw="+callbackInt(p.args));
                    sessionActive = false;
                    sessionGeneration++;
                    VsChannel.publishEpoch(sessionGeneration,false);
                    if (media != null) media.ended(p.thisObject);
                    if(IapBridge.carPlay==p.thisObject)IapBridge.carPlay=null;
                    VideoMessages.stopEngine("session finalized");
                    diagnostic.endObserved("DiPO finalization callback; initiating cause unknown");
                    m.log("[session] finalized");
                }
            }
        };
        m.hook(app.classLoader, "dipo.carplay.session_started", new MethodHook() {
            @Override
            protected void afterHookedMethod(Param p) {
                synchronized(lifecycle){
                    if(!m.enabled()||p.thisObject==null)return;
                    if(sessionActive)diagnostic.lifecycle(lifecycle.owns(p.thisObject)
                            ?"DiPO start while active; same service (new generation retained)"
                            :"DiPO start while active; replacement service");
                    if(!lifecycle.start(p.thisObject))return;
                    sessionGeneration++;
                    sessionStartedElapsed=android.os.SystemClock.elapsedRealtime();
                    sessionActive = true;
                    VsChannel.publishEpoch(sessionGeneration,true);
                    diagnostic.start(sessionGeneration);
                    diagnostic.owned(VsChannel.currentEpoch(),"[projection-lifecycle] start transport_raw="+callbackInt(p.args));
                    if (media != null) media.started(p.thisObject);
                    m.log("[session] started generation=" + sessionGeneration);
                    IapBridge.carPlay = p.thisObject;
                    VideoUi.install(p.thisObject, app.classLoader);
                }
            }
        });
        m.hook(app.classLoader, "dipo.carplay.session_finalized", copy);
        if(diagnostic.captureEnabled()){
            // Mapped HMG-API 1.1.0 observation points only; never alter the OEM result.
            try{
                m.hook(app.classLoader,"dipo.carplay.screen_timeout",new MethodHook(){
                    @Override protected void afterHookedMethod(Param p){
                        synchronized(lifecycle){
                            if(sessionActive&&lifecycle.owns(p.thisObject))
                                diagnostic.owned(VsChannel.currentEpoch(),"[projection-lifecycle] screen timeout observed");
                        }
                    }
                });
            }catch(Throwable t){diagnostic.lifecycle("DiPO screen timeout observation hook unavailable");}
            try{
                m.hook(app.classLoader,"dipo.carplay.decode_failure",new MethodHook(){
                    @Override protected void afterHookedMethod(Param p){
                        synchronized(lifecycle){
                            if(sessionActive&&lifecycle.owns(p.thisObject))
                                diagnostic.owned(VsChannel.currentEpoch(),"[projection-lifecycle] decode_failure raw="+callbackInt(p.args));
                        }
                    }
                });
            }catch(Throwable t){diagnostic.lifecycle("DiPO decoder observation hook unavailable");}
        }
        // Private K5 experiment: exact DiPO fingerprint and presentation-only method.
        // Low-level hook is outside HookPlan; retain OEM behavior on any uncertainty.
        if (app.context != null && "edc6f75f5ccf79b63dc85a0902b63d91".equals(ModContext.md5("/system/app/HKMC_DiPO.odex"))) {
            try {
                final android.content.Context mediaContext = app.context;
                Class<?> service = hmgapi.hook.Hooks.findClass("com.daudio.app.dipo.service.DipoService", app.classLoader);
                java.lang.reflect.Method osd = hmgapi.hook.Hooks.findMethodExact(service, "b", int.class, boolean.class);
                if (osd.getReturnType() == void.class && java.lang.reflect.Modifier.isPrivate(osd.getModifiers())) {
                    hmgapi.hook.Hooks.findAndHookMethod(service, "b", int.class, boolean.class, new MethodHook() {
                        @Override protected void beforeHookedMethod(Param p) {
                            try {
                                if (!m.enabled() || !m.settingBoolean("k5_integration", true)
                                        || !m.settingBoolean("suppress_stock_media", false)
                                        || !sessionActive || !VolumePanel.foreground(mediaContext)) return;
                                p.setResult(null);
                            } catch (Throwable ignored) { /* Fail open. */ }
                        }
                    });
                    m.log("[media-osd] exact K5 presentation hook installed (opt-in)");
                }
            } catch (Throwable t) {
                m.log("[media-osd] hook unavailable; OEM retained: " + t);
            }
        }

        m.log("M4 in " + app.processName + "; restart-count guard removed");
    }

    static int callbackInt(Object[] args){
        return args!=null&&args.length==1&&args[0] instanceof Integer?(Integer)args[0]:Integer.MIN_VALUE;
    }

    @Override public void onEnabled(ModContext m, boolean enabled) {
        if (!enabled) {
            synchronized(lifecycle){
                Object old=lifecycle.clear();
                sessionActive=false;sessionGeneration++;VsChannel.publishEpoch(sessionGeneration,false);
                if(media!=null&&old!=null)media.ended(old);
                IapBridge.carPlay=null;
                VideoMessages.stopEngine("mod disabled");
                NcpuDiagnostics d=diagnostics;if(d!=null)d.finish("mod disabled");
            }
            theme.unregister(m);
        }
        m.log("[runtime] enabled=" + enabled + "; restart required to change advertised capabilities");
    }

    /** Only PPS owns scale settings; CPUL is the native execution host when both are on.
     * Read the public state at process startup, not a stale PPS private file. */
    static void writeDelegatedScale(File dir, ModContext m) {
        int percent = 100;
        try {
            java.io.FileInputStream in = new java.io.FileInputStream("/data/hmgapi/public/state.json");
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            try {
                byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) {
                    if (out.size() + n > 4 * 1024 * 1024) throw new java.io.IOException("state too large");
                    out.write(buffer, 0, n);
                }
            } finally { in.close(); }
            org.json.JSONObject mods = new org.json.JSONObject(out.toString("UTF-8")).getJSONObject("mods");
            org.json.JSONObject pps = mods.optJSONObject("phone-projection-scaling");
            if (pps != null && pps.optBoolean("enabled", false)) {
                int candidate = Integer.parseInt(pps.getJSONObject("settings").optString("carplay_scale", "100"));
                if (candidate >= 50 && candidate <= 100 && candidate % 5 == 0) percent = candidate;
            }
        } catch (Exception e) { m.log("[scaling] optional provider unavailable; using stock dimensions"); }
        File file = new File(dir, "cpc-size");
        File tmp = new File(dir, "cpc-size.tmp");
        try {
            // Remove the RC4 hardcoded value before writing the new startup snapshot.
            if (file.exists() && !file.delete()) throw new java.io.IOException("cannot reset old scale");
            FileWriter writer = new FileWriter(tmp);
            try { writer.write(percent + "\n"); } finally { writer.close(); }
            if (!tmp.renameTo(file)) throw new java.io.IOException("scale rename failed");
            m.log("[scaling] hosted scale " + percent + "% (PPS settings only)");
        } catch (Exception e) {
            tmp.delete();
            file.delete();
            // If deletion failed, truncate the old value to stock if possible.
            if (file.exists()) try {
                FileWriter reset = new FileWriter(file);
                try { reset.write("100\n"); } finally { reset.close(); }
            } catch (Exception ignored) {}
            m.error("[scaling] cannot reset/write hosted scale; verify stock dimensions", e);
        }
    }

    /** the dock position setting, for the native /info hook (files/cpc-dock: 0 auto, 1 bottom, 2 side) */
    static void writeDock(File dir, String dock) {
        File f = new File(dir, "cpc-dock");
        try {
            int edge = Integer.parseInt(dock.trim());
            if (edge < 0 || edge > 4) edge = 1;
            FileWriter w = new FileWriter(f);
            try {
                w.write(edge + "\n");
            } finally {
                w.close();
            }
            mod.log("CarPlay dock edge " + edge);
        } catch (Exception e) {
            f.delete();
            mod.log("CarPlay dock: bottom (" + e + ")");
        }
    }

    /** an on/off experiment for the native /info hook: the file holds 1 while on */
    static void writeFlag(File dir, String name, boolean on, String what) {
        File f = new File(dir, name);
        if (!on) {
            f.delete();
            return;
        }
        try {
            FileWriter w = new FileWriter(f);
            try {
                w.write("1\n");
            } finally {
                w.close();
            }
            mod.log(what + " on (experiment)");
        } catch (Exception e) {
            f.delete();
        }
    }

    /** a small number for the native hooks; 0 deletes the file */
    static void writeNumber(File dir, String name, int value, String what) {
        File f = new File(dir, name);
        if (value == 0) {
            f.delete();
            return;
        }
        try {
            FileWriter w = new FileWriter(f);
            try {
                w.write(value + "\n");
            } finally {
                w.close();
            }
            mod.log(what + " on (experiment)");
        } catch (Exception e) {
            f.delete();
        }
    }

}
