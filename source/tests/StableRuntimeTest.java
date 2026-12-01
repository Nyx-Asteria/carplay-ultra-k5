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
            for(int i=0;i<32;i++){
                boolean verified=(i&1)!=0,enabled=(i&2)!=0,climate=(i&4)!=0,volume=(i&8)!=0,ultra=(i&16)!=0;
                int expected=!verified||!enabled?0:climate||volume||ultra?2:1;
                check(StableRuntime.mode(verified,enabled,climate,volume,ultra)==expected,"ownership matrix "+i);
            }
            for(int mode=0;mode<=2;mode++){
                check(StableRuntime.publishMode(dir,mode),"mode publication");
                check(new String(java.nio.file.Files.readAllBytes(new File(dir,"cpc-runtime").toPath()),"UTF-8").equals(mode+"\n"),"exact mode file");
            }
            check(!StableRuntime.publishMode(dir,3),"invalid mode");
            System.out.println("StableRuntimeTest passed");
        }finally{SessionLogWriter.delete(dir);}
    }
}
