package ioniq6.cpclimate;
import android.app.ActivityManager;
import android.content.Context;
import android.os.IBinder;
import android.os.Parcel;
import hmgapi.hook.ModContext;
import java.util.List;

/** Diagnostic-only readbacks. Dedicated worker; no writes, keepalives, or
 * foreground activity names. A stalled Binder does not block the logger. */
final class ProjectionObservation extends Thread {
    private final Context context;
    private final NcpuDiagnostics sink;
    private final VsChannel[] lanes;
    private final int mode=CarApi.code(CarAudio.IFACE,"getAudioMode","()I");
    private final int stream=CarApi.code(CarAudio.IFACE,"getCurStreamType","()I");
    private final boolean firmware="7c99638e39c369c45fab9c485b103cf0".equals(ModContext.md5("/system/framework/automotive.odex"));
    ProjectionObservation(Context c,NcpuDiagnostics sink,VsChannel[] lanes){
        super("ncpu-projection-observation");context=c;this.sink=sink;this.lanes=lanes;setDaemon(true);
    }
    private int read(IBinder b,int code)throws Exception{
        if(code<0||b==null)return -1;
        Parcel data=Parcel.obtain(),reply=Parcel.obtain();
        try{
            data.writeInterfaceToken(CarAudio.IFACE);
            if(!b.transact(code,data,reply,0))return -1;
            reply.readException();return reply.dataAvail()>=4?reply.readInt():-1;
        }finally{data.recycle();reply.recycle();}
    }
    private String foreground(){
        try{
            if(context==null)return "unknown";
            ActivityManager am=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
            List<ActivityManager.RunningTaskInfo> tasks=am==null?null:am.getRunningTasks(1);
            if(tasks==null||tasks.isEmpty()||tasks.get(0).topActivity==null)return "unknown";
            return CpClimate.DIPO.equals(tasks.get(0).topActivity.getPackageName())?"dipo":"other";
        }catch(Throwable ignored){return "unknown";}
    }
    public void run(){
        while(sink.captureEnabled()&&!isInterrupted()){
            VsChannel.Epoch owner=VsChannel.currentEpoch();
            if(VsChannel.epochCurrent(owner)){
                for(VsChannel lane:lanes)if(lane!=null)lane.observeTraffic(owner);
                int m=-1,s=-1;
                if(firmware)try{
                    IBinder b=CarClimate.service(CarAudio.SERVICE);
                    if(b!=null&&CarAudio.IFACE.equals(b.getInterfaceDescriptor())){
                        m=read(b,mode);s=read(b,stream);
                        if(m<0||s<0||m!=read(b,mode)||s!=read(b,stream))m=s=-1;
                    }
                }catch(Throwable ignored){m=s=-1;}
                String foreground=foreground();
                if(VsChannel.epochCurrent(owner))sink.owned(owner,"[projection-audio] mode="+m+" stream="+s+" foreground="+foreground);
            }
            try{Thread.sleep(5000);}catch(InterruptedException e){return;}
        }
    }
}
