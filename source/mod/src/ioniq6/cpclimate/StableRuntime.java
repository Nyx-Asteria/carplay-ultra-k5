package ioniq6.cpclimate;
import java.io.File;
/** Stable startup refuses to inherit experimental native switches from prior builds. */
final class StableRuntime {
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
