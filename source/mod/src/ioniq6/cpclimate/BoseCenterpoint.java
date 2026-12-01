package ioniq6.cpclimate;
import android.os.IBinder;
import android.os.Parcel;
import android.os.SystemClock;
import hmgapi.hook.ModContext;

/** Read-only OEM Centerpoint feedback. Independent of volume presentation.
 * Neither InitialCarInfo's cache setter nor reset is a verified sound command. */
final class BoseCenterpoint {
    static final int BOSE_CP=48;
    private final int availability=CarApi.code(CarAudio.IFACE,"getSoundAvailability","(I)I");
    private final int setting=CarApi.code(CarAudio.IFACE,"getSoundSetting","(I)I");
    private final int mode=CarApi.code(CarAudio.IFACE,"getAudioMode","()I");
    private final int stream=CarApi.code(CarAudio.IFACE,"getCurStreamType","()I");
    private final boolean fingerprint="7c99638e39c369c45fab9c485b103cf0".equals(ModContext.md5("/system/framework/automotive.odex"));
    private long generation=-1,lastPoll=-1;
    private Sample sample;
    private String logged="";
    private final VsChannel.Log log;
    BoseCenterpoint(VsChannel.Log log){this.log=log;}
    boolean supported(){return fingerprint&&availability>0&&setting>0&&mode>0&&stream>0;}
    static final class Sample{
        final long generation,at;
        final int mode,stream,availability,setting;
        Sample(long g,long at,int mode,int stream,int a,int s){
            generation=g;this.at=at;this.mode=mode;this.stream=stream;availability=a;setting=s;
        }
        boolean current(long g,int m,int s,long now){
            return generation==g&&mode>=0&&stream>=0&&mode==m&&stream==s&&at>=0&&now>=at&&now-at<=10000;
        }
        String label(){
            // Keep raw state visible until on/off semantics are vehicle-confirmed.
            return availability==0?"Unavailable":availability==1&&(setting==0||setting==1)?"Available / state "+setting:VehiclePage.NONE;
        }
    }
    private int read(IBinder b,int code,int... args)throws Exception{
        Parcel data=Parcel.obtain(),reply=Parcel.obtain();
        try{
            data.writeInterfaceToken(CarAudio.IFACE);
            for(int arg:args)data.writeInt(arg);
            if(!b.transact(code,data,reply,0))throw new IllegalStateException("rejected getter");
            reply.readException();
            if(reply.dataAvail()<4)throw new IllegalStateException("missing getter");
            return reply.readInt();
        }finally{data.recycle();reply.recycle();}
    }
    String refresh(VsChannel.Epoch owner){
        if(!supported()||!VsChannel.epochCurrent(owner))return VehiclePage.NONE;
        long g=owner.generation,now=SystemClock.elapsedRealtime();
        if(generation!=g){generation=g;lastPoll=-1;sample=null;logged="";}
        try{
            IBinder b=CarClimate.service(CarAudio.SERVICE);
            if(b==null||!CarAudio.IFACE.equals(b.getInterfaceDescriptor()))throw new IllegalStateException("audio service unavailable");
            int m=read(b,mode),s=read(b,stream);
            if(m<0||s<0)throw new IllegalStateException("unknown audio source");
            if(sample==null||!sample.current(g,m,s,now)||lastPoll<0||now-lastPoll>=5000){
                if(lastPoll>=0&&now-lastPoll<1000)return VehiclePage.NONE;
                lastPoll=now;
                int a=read(b,availability,BOSE_CP),value=a==1?read(b,setting,BOSE_CP):-1;
                Sample next=new Sample(g,now,m,s,a,value);
                if(!next.current(g,read(b,mode),read(b,stream),SystemClock.elapsedRealtime())
                        ||!VsChannel.epochCurrent(owner)){sample=null;return VehiclePage.NONE;}
                sample=next;
                String status="mode="+m+" stream="+s+" availability="+a+" setting="+value;
                if(!status.equals(logged)){logged=status;log.log("[audio-bose] Centerpoint "+status);}
            }
            return sample!=null&&sample.current(g,m,s,SystemClock.elapsedRealtime())&&VsChannel.epochCurrent(owner)?sample.label():VehiclePage.NONE;
        }catch(Throwable e){
            sample=null;
            String status="unavailable: "+e.getClass().getSimpleName();
            if(!status.equals(logged)){logged=status;log.log("[audio-bose] "+status);}
            return VehiclePage.NONE;
        }
    }
}
