package ioniq6.cpclimate;
import android.content.Context;
import android.content.Intent;
import hmgapi.hook.*;
import java.lang.reflect.*;
import java.util.concurrent.*;

/** Passive RadioNA listener observation; does not replace OEM listener or
 * request channels. All cross-process payloads bounded; only observed OEM channel art. */
final class SxmCatalogBridge {
    static final String ACTION="ioniq6.cpclimate.SXM_CATALOG";
    static final String PERMISSION="android.permission.DEVICE_POWER";
    private static final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,0L,TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<Runnable>(8),new ThreadPoolExecutor.DiscardPolicy());
    static boolean enabled(ModContext m){return m.enabled()&&m.settingBoolean("k5_integration",true)&&m.settingBoolean("sxm_schema_test",false);}
    private static Field field(Class<?> type,String name,Class<?> expected)throws Exception{
        Field f=type.getDeclaredField(name);if(f.getType()!=expected)throw new IllegalStateException(name);
        f.setAccessible(true);return f;
    }
    static void install(final ModContext m,final Context context){
        if(!enabled(m)||!"a909ed44ac10909a83af0a1109e12f92".equals(ModContext.md5("/system/app/HKMC_RadioNA.odex")))return;
        try{
            if(context.checkCallingOrSelfPermission(PERMISSION)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
            ClassLoader cl=context.getClassLoader();
            Class<?> listener=Hooks.findClass("com.hkmc.av.app.radiona.SXMRadioAppService$SXM65HNaListener",cl);
            final Class<?> channel=Hooks.findClass("com.hkmc.media.sxm65h.Channel",cl);
            final Field id=field(channel,"mChannelID",int.class),service=field(channel,"mServiceID",int.class);
            final Field sub=field(channel,"mIsSubscribed",int.class),skip=field(channel,"mIsSkipped",int.class);
            final Field name=field(channel,"mChannelLongName",String.class);
            Class<?> array=Array.newInstance(channel,0).getClass();
            if(Hooks.findMethodExact(listener,"onAllAvailableChannelsReceived",array,int.class).getReturnType()==void.class){
                Hooks.findAndHookMethod(listener,"onAllAvailableChannelsReceived",array,int.class,new MethodHook(){
                    @Override protected void afterHookedMethod(Param p){
                        try{
                            if(!enabled(m)||p.args[0]==null)return;
                            Object rows=p.args[0];int n=Array.getLength(rows);if(n>SxmCatalog.MAX)return;
                            int[] ids=new int[n],services=new int[n],subs=new int[n],skips=new int[n];String[] names=new String[n];
                            for(int i=0;i<n;i++){
                                Object row=Array.get(rows,i);
                                ids[i]=-1;
                                if(!channel.isInstance(row))continue;
                                ids[i]=id.getInt(row);services[i]=service.getInt(row);subs[i]=sub.getInt(row);skips[i]=skip.getInt(row);
                                names[i]=SxmCatalog.bounded((String)name.get(row));
                            }
                            send(m,context,new Intent(ACTION).putExtra("ids",ids).putExtra("services",services)
                                    .putExtra("subs",subs).putExtra("skips",skips).putExtra("names",names));
                        }catch(Throwable ignored){}
                    }
                });
                m.log("[radio-sxm] decoded catalog observer installed");
            }
            try{
                final Field title=field(channel,"mTitle",String.class),artist=field(channel,"mArtist",String.class);
                // Firmware getter getCurrentChannelNumber is a single optimized
                // int field read; retain raw number only as observation.
                // getCurrentTunedChannelNumber performs additional calls, so do
                // not invoke it on the OEM callback thread.
                final Field[] numberFields=new Field[3];
                try{
                    numberFields[0]=field(listener,"this$0",Hooks.findClass("com.hkmc.av.app.radiona.SXMRadioAppService",cl));
                    numberFields[1]=field(numberFields[0].getType(),"mCurrentChannel",channel);
                    numberFields[2]=field(numberFields[0].getType(),"mCurrentChannelNumber",int.class);
                }catch(Throwable ignored){
                    // Optional number evidence must not disable live metadata.
                    java.util.Arrays.fill(numberFields,null);
                }
                if(Hooks.findMethodExact(listener,"onCurrentChannelUpdated",channel).getReturnType()!=void.class)return;
                Hooks.findAndHookMethod(listener,"onCurrentChannelUpdated",channel,new MethodHook(){
                    @Override protected void afterHookedMethod(Param p){
                        try{
                            if(!enabled(m)||!channel.isInstance(p.args[0]))return;
                            Object row=p.args[0];
                            Intent event=new Intent(ACTION).putExtra("liveId",id.getInt(row))
                                .putExtra("liveService",service.getInt(row)).putExtra("liveName",SxmCatalog.bounded((String)name.get(row)))
                                .putExtra("liveTitle",SxmCatalog.bounded((String)title.get(row))).putExtra("liveArtist",SxmCatalog.bounded((String)artist.get(row)));
                            try{
                                if(numberFields[0]==null)throw new IllegalStateException("number observation unavailable");
                                Field outer=numberFields[0],currentChannel=numberFields[1],currentNumber=numberFields[2];
                                Object app=outer.get(p.thisObject),current=currentChannel.get(app);
                                if(channel.isInstance(current)&&id.getInt(current)==id.getInt(row)&&service.getInt(current)==service.getInt(row)){
                                    int number=currentNumber.getInt(app);
                                    if(number>=0&&currentChannel.get(app)==current&&currentNumber.getInt(app)==number)
                                        event.putExtra("displayNumber",number);
                                }
                            }catch(Throwable ignored){}
                            send(m,context,event);
                        }catch(Throwable ignored){}
                    }
                });
                m.log("[radio-sxm] current-channel observer installed");
            }catch(Throwable t){m.log("[radio-sxm] live observer withheld: "+t.getClass().getSimpleName());}
            try{
                // DEX debug parameter names: channelID, imageType, imageFormat, filename.
                // Do not guess image-type semantics or proactively request artwork.
                if(Hooks.findMethodExact(listener,"onChannelArtReceived",int.class,int.class,int.class,String.class).getReturnType()!=void.class)return;
                Hooks.findAndHookMethod(listener,"onChannelArtReceived",int.class,int.class,int.class,String.class,new MethodHook(){
                    @Override protected void afterHookedMethod(Param p){
                        try{
                            if(!enabled(m)||!(p.args[3] instanceof String))return;
                            final int id=((Number)p.args[0]).intValue();
                            final String file=(String)p.args[3];
                            final long at=android.os.SystemClock.elapsedRealtime();
                            if(id<0||file.isEmpty()||file.length()>512)return;
                            worker.execute(new Runnable(){public void run(){
                                try{
                                    long age=android.os.SystemClock.elapsedRealtime()-at;
                                    if(!enabled(m)||age<0||age>1000)return;
                                    byte[] image=SxmArtwork.read(new java.io.File("/data/data/com.hkmc.media.sxm65h/sms_hb/channelart"),file);
                                    age=android.os.SystemClock.elapsedRealtime()-at;
                                    if(image!=null&&enabled(m)&&age>=0&&age<=1000)
                                        context.sendBroadcast(new Intent(ACTION).setPackage(CpClimate.DIPO)
                                            .putExtra("received",at).putExtra("artId",id).putExtra("artwork",image),PERMISSION);
                                }catch(Throwable ignored){}
                            }});
                        }catch(Throwable ignored){}
                    }
                });
                m.log("[radio-sxm] channel artwork observer installed");
            }catch(Throwable t){m.log("[radio-sxm] artwork observer withheld: "+t.getClass().getSimpleName());}
        }catch(Throwable t){m.log("[radio-sxm] catalog observer withheld: "+t.getClass().getSimpleName());}
    }
    private static void send(final ModContext m,final Context c,final Intent event){
        final long at=android.os.SystemClock.elapsedRealtime();
        event.setPackage("com.daudio.app.dipo").putExtra("received",at);
        worker.execute(new Runnable(){public void run(){
            try{long age=android.os.SystemClock.elapsedRealtime()-at;
                if(enabled(m)&&age>=0&&age<=1000)c.sendBroadcast(event,PERMISSION);
            }catch(Throwable ignored){}
        }});
    }
}
