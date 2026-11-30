package ioniq6.cpclimate;
import java.io.File;
/** Stable startup refuses to inherit experimental native switches from prior builds. */
final class StableRuntime {
    static final int STOCK=0, SCALE_ONLY=1, FULL=2;
    static int mode(boolean verified,boolean enabled,boolean climate,boolean volume,boolean ultra){
        return !verified||!enabled?STOCK:climate||volume||ultra?FULL:SCALE_ONLY;
    }
    static boolean publishMode(File directory,int mode){
        File target=new File(directory,"cpc-runtime"),tmp=new File(directory,"cpc-runtime.tmp");
        try{
            if(mode<STOCK||mode>FULL||!directory.isDirectory())return false;
            if(target.exists()&&(!target.isFile()||!target.delete()))return false;
            if(tmp.exists()&&(!tmp.isFile()||!tmp.delete()))return false;
            java.io.FileWriter writer=new java.io.FileWriter(tmp);
            try{writer.write(Integer.toString(mode)+"\n");}finally{writer.close();}
            return tmp.renameTo(target);
        }catch(Exception e){return false;}
        finally{if(tmp.isFile())tmp.delete();}
    }
    private static final String[] EXPERIMENTS={"cpc-iap","cpc-xenable","cpc-hid","cpc-video-nosound","cpc-video-nopicture"};
    static boolean clearExperimentalFlags(File directory){
        if(!directory.isDirectory())return false;
        boolean ok=true;
        for(String name:EXPERIMENTS){
            File flag=new File(directory,name);
            if(flag.exists()&&(!flag.isFile()||!flag.delete()))ok=false;
            if(flag.exists())ok=false;
        }
        return ok;
    }
}
