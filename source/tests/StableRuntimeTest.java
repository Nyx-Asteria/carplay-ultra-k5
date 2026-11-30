package ioniq6.cpclimate;
import java.io.*;
public final class StableRuntimeTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        File dir=File.createTempFile("ncpu-stable","");check(dir.delete()&&dir.mkdir(),"temp directory");
        try{
            for(String name:new String[]{"cpc-iap","cpc-xenable","cpc-hid","cpc-video-nosound","cpc-video-nopicture","cpc-uisync","cpc-ultra","cpc-diagnostic"}){
                FileWriter w=new FileWriter(new File(dir,name));try{w.write("1");}finally{w.close();}
            }
            check(StableRuntime.clearExperimentalFlags(dir),"stale experiments removed");
            check(!new File(dir,"cpc-xenable").exists()&&!new File(dir,"cpc-hid").exists(),"video and HID cleared");
            check(new File(dir,"cpc-uisync").exists()&&new File(dir,"cpc-ultra").exists()&&new File(dir,"cpc-diagnostic").exists(),"supported settings preserved");
            File invalid=new File(dir,"cpc-iap");check(invalid.mkdir(),"unexpected directory");
            check(!StableRuntime.clearExperimentalFlags(dir)&&invalid.isDirectory(),"unexpected flag type withholds patch");
            System.out.println("StableRuntimeTest passed");
        }finally{SessionLogWriter.delete(dir);}
    }
}
