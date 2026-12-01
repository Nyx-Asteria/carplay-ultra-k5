package ioniq6.cpclimate;
import java.io.*;
import java.util.*;
/** API19 logcat reader. Bounded line storage and replay dedup. Never persist raw lines. */
final class NativeDiagnosticCapture extends Thread{
    private final NcpuDiagnostics sink;
    private final int pid=android.os.Process.myPid();
    private final long born=System.currentTimeMillis();
    private long latest=born-1000;
    private final LinkedHashMap<String,Boolean> seen=new LinkedHashMap<String,Boolean>(128,0.75f,true){
        protected boolean removeEldestEntry(Map.Entry<String,Boolean> entry){return size()>512;}
    };
    NativeDiagnosticCapture(NcpuDiagnostics sink){super("ncpu-native-observer");setDaemon(true);this.sink=sink;}
    static String boundedLine(Reader reader)throws IOException{
        StringBuilder b=new StringBuilder();boolean overflow=false;
        while(true){
            int ch=reader.read();
            if(ch==-1)return b.length()==0&&!overflow?null:overflow?"":b.toString();
            if(ch==10)return overflow?"":b.toString();
            if(b.length()<1024)b.append((char)ch);else overflow=true;
        }
    }
    public void run(){
        while(sink.captureEnabled()&&!isInterrupted()){
            Process process=null;
            try{
                process=new ProcessBuilder("logcat","-v","threadtime","-s","TccCarPlay:*").redirectErrorStream(true).start();
                Reader reader=new BufferedReader(new InputStreamReader(process.getInputStream(),"UTF-8"));
                try{
                    String line;
                    while(sink.captureEnabled()&&(line=boundedLine(reader))!=null){
                        NativeDiagnosticLine event=NativeDiagnosticLine.parse(line,pid,System.currentTimeMillis());
                        if(event==null||event.wall<born-1000||event.wall<latest-5000)continue;
                        String key=event.wall+" "+event.message;
                        if(seen.put(key,Boolean.TRUE)!=null)continue;
                        latest=Math.max(latest,event.wall);
                        sink.nativeObservation(event);
                    }
                }finally{reader.close();}
            }catch(Exception ignored){}
            finally{if(process!=null)process.destroy();}
            if(!sink.captureEnabled())return;
            sink.lifecycle("native log reader ended; observation gap");
            try{Thread.sleep(2000);}catch(InterruptedException e){return;}
        }
    }
}
