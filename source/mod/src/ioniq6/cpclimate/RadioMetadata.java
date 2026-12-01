package ioniq6.cpclimate;

import android.content.Context;
import android.content.Intent;
import hmgapi.hook.*;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.*;

/** Separate radio observer, never depends on volume presentation eligibility.
 * Fingerprinted system process only. No Binder or broadcast on OEM callback thread. */
final class RadioMetadata {
    static final String ACTION="ioniq6.cpclimate.RADIO_METADATA";
    static final String PERMISSION="android.permission.DEVICE_POWER";
    private static final String MD5="04fd3c2e9bc7444c2ae812b57a83ac5d";
    private static final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<Runnable>(16),new ThreadPoolExecutor.DiscardPolicy());
    private static boolean enabled(ModContext m){return m.enabled()&&m.settingBoolean("k5_integration",true);}
    static void install(final ModContext m,final Context context,Object loader){
        if(!enabled(m)||!MD5.equals(ModContext.md5("/system/framework/automotive-service.odex")))return;
        try{
            if(android.os.Process.myUid()!=1000||context.checkCallingOrSelfPermission(PERMISSION)!=android.content.pm.PackageManager.PERMISSION_GRANTED
                    ||context.getPackageManager().getApplicationInfo("com.daudio.app.dipo",0).uid!=1000)return;
            ClassLoader cl=(ClassLoader)Points.get(null,"framework.hkmc_loader.class_loader",loader);
            if(cl==null)return;
            Class<?> radio=Hooks.findClass("com.hkmc.micom.RadioService",cl);
            final Field raw=radio.getDeclaredField("mLastFMFrequency");
            final Field program=radio.getDeclaredField("mCurrentFMSPSNumber");
            final Method getter=Hooks.findMethodExact(radio,"getLastFMFrequency");
            if(raw.getType()!=int.class||program.getType()!=int.class||getter.getReturnType()!=int.class)return;
            raw.setAccessible(true);program.setAccessible(true);
            installOne(m,context,radio,raw,program,getter,"onHDRadioSISNameReceived",0,int.class,String.class);
            installOne(m,context,radio,raw,program,getter,"onHDRadioID3TagChanged",1,int.class,int.class,String.class);
            installOne(m,context,radio,raw,program,getter,"onHDRadioID3AlbumArtReceived",2,byte[].class,String.class);
            installOne(m,context,radio,raw,program,getter,"updateSPSNumber",3,int.class,int.class);
            installOne(m,context,radio,raw,program,getter,"clearID3Data",4);
            installRds(m,context,radio,raw,program,getter,cl);
        }catch(Throwable t){m.log("[radio-meta] setup withheld: "+t.getClass().getSimpleName());}
    }
    /** RDS PS supplies a PI code, not frequency. Only accept a matching
     * station record returned by the OEM's own PI lookup. */
    private static void installRds(final ModContext m,final Context context,Class<?> radio,
            final Field raw,final Field program,final Method getter,ClassLoader cl){
        try{
            final Class<?> row=Hooks.findClass("com.hkmc.media.RdsStationInfo",cl);
            final Field pi=row.getDeclaredField("mPicode"),freq=row.getDeclaredField("mFreq");
            final Method lookup=Hooks.findMethodExact(radio,"getStationInfoFromPIcode",int.class);
            if(pi.getType()!=int.class||freq.getType()!=int.class||lookup.getReturnType()!=row
                    ||Hooks.findMethodExact(radio,"onRdsStationPSReceived",int.class,String.class).getReturnType()!=void.class)return;
            pi.setAccessible(true);freq.setAccessible(true);lookup.setAccessible(true);
            Hooks.findAndHookMethod(radio,"onRdsStationPSReceived",int.class,String.class,new MethodHook(){
                @Override protected void afterHookedMethod(Param p){
                    try{
                        if(!enabled(m)||!(p.args[1] instanceof String))return;
                        final String name=(String)p.args[1];
                        if(name.length()>256)return;
                        final int code=((Number)p.args[0]).intValue();
                        if(code<0||code>65535)return;
                        final Object service=p.thisObject;
                        final int captured=raw.getInt(service),sps=program.getInt(service);
                        final long khz=K5Radio.fmKhz(captured),at=android.os.SystemClock.elapsedRealtime();
                        if(!FmCatalog.valid(khz))return;
                        worker.execute(new Runnable(){public void run(){
                            try{
                                if(!enabled(m)||android.os.SystemClock.elapsedRealtime()-at>500
                                        ||raw.getInt(service)!=captured||program.getInt(service)!=sps)return;
                                Object match=lookup.invoke(service,code);
                                if(!row.isInstance(match))return;
                                int foundPi=pi.getInt(match),foundFreq=freq.getInt(match);
                                if(!FmMetadata.matchesRds(code,foundPi,khz,foundFreq))return;
                                if(((Integer)getter.invoke(service)).intValue()!=captured
                                        ||raw.getInt(service)!=captured||program.getInt(service)!=sps
                                        ||android.os.SystemClock.elapsedRealtime()-at>500)return;
                                context.sendBroadcast(new Intent(ACTION).setPackage(CpClimate.DIPO)
                                    .putExtra("frequency",khz).putExtra("received",at).putExtra("program",sps)
                                    .putExtra("rds",true).putExtra("text",name),PERMISSION);
                            }catch(Throwable ignored){}
                        }});
                    }catch(Throwable ignored){}
                }
            });
            m.log("[radio-meta] observed RDS PI lookup");
        }catch(Throwable t){m.log("[radio-meta] RDS PI observer withheld: "+t.getClass().getSimpleName());}
    }
    private static void installOne(final ModContext m,final Context context,Class<?> radio,final Field raw,
                                   final Field program,final Method getter,String name,final int kind,Class<?>... types){
        try{
            if(Hooks.findMethodExact(radio,name,types).getReturnType()!=void.class)return;
            Object[] args=new Object[types.length+1];System.arraycopy(types,0,args,0,types.length);
            args[types.length]=new MethodHook(){
                @Override protected void afterHookedMethod(Param p){
                    try{
                        if(!enabled(m))return;
                        final Object service=p.thisObject;
                        final int captured=raw.getInt(service),capturedProgram=program.getInt(service);
                        final long khz=K5Radio.fmKhz(captured),at=android.os.SystemClock.elapsedRealtime();
                        if(!FmCatalog.valid(khz))return;
                        final Intent event=new Intent(ACTION).setPackage("com.daudio.app.dipo")
                                .putExtra("frequency",khz).putExtra("received",at).putExtra("program",capturedProgram);
                        if(kind==0){
                            if(!(p.args[1] instanceof String)||((String)p.args[1]).length()>256)return;
                            event.putExtra("field",0).putExtra("text",(String)p.args[1]);
                        }else if(kind==1){
                            int reported=((Number)p.args[0]).intValue(),tag=((Number)p.args[1]).intValue();
                            if(reported!=1||capturedProgram!=1||tag<0||tag>2||!(p.args[2] instanceof String)||((String)p.args[2]).length()>256)return;
                            event.putExtra("field",tag+1).putExtra("text",(String)p.args[2]);
                        }else if(kind==2){
                            if(!(p.args[0] instanceof byte[])||!(p.args[1] instanceof String))return;
                            byte[] bytes=(byte[])p.args[0];String file=(String)p.args[1];
                            if(!FmMetadata.logoMatches(file,khz)||!FmMetadata.supported(bytes))return;
                            event.putExtra("file",file).putExtra("artwork",bytes.clone());
                        }else if(kind==3){
                            event.putExtra("spsBand",((Number)p.args[0]).intValue()).putExtra("spsValue",((Number)p.args[1]).intValue());
                        }else if(kind==4)event.putExtra("clearTags",true);
                        worker.execute(new Runnable(){public void run(){
                            try{
                                long age=android.os.SystemClock.elapsedRealtime()-at;
                                if(!enabled(m)||age<0||age>500||raw.getInt(service)!=captured||program.getInt(service)!=capturedProgram)return;
                                if(((Integer)getter.invoke(service)).intValue()!=captured||raw.getInt(service)!=captured)return;
                                context.sendBroadcast(event,PERMISSION);
                            }catch(Throwable ignored){}
                        }});
                    }catch(Throwable ignored){}
                }
            };
            Hooks.findAndHookMethod(radio,name,args);
            m.log("[radio-meta] observed "+name);
        }catch(Throwable t){m.log("[radio-meta] "+name+" withheld: "+t.getClass().getSimpleName());}
    }
}
