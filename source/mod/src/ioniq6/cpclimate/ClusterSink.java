package ioniq6.cpclimate;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * The CarPlay Ultra experiment's virtual cluster: the native SETUP handler sends the phone's
 * cluster screen stream (type 111) here, and this takes the video and throws it away, so iOS
 * sees a cluster display that works. Nothing is decrypted or shown; it logs how much came in.
 */
final class ClusterSink extends Thread {
    static final int PORT = 7132;
    private final AuxiliarySocketSlot slot=new AuxiliarySocketSlot();
    void retireStale(){slot.retireStale();}

    final VsChannel.Log out;
    final int port;
    final String what;

    ClusterSink(VsChannel.Log out) {
        this(out, PORT, "cluster");
    }

    /** a sink for another stream the phone opens (the videoPlayback experiment's data streams) */
    ClusterSink(VsChannel.Log out, int port, String what) {
        super("cp-climate-" + what);
        this.out = out;
        this.port = port;
        this.what = what;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            ServerSocket s = new ServerSocket();
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(port));
            Thread worker=new Thread("ncpu-cluster-worker"){
                public void run(){
                    try{
                        AuxiliarySocketSlot.Connection connection;
                        while((connection=slot.take())!=null)drain(connection);
                    }catch(InterruptedException e){Thread.currentThread().interrupt();}
                    finally{slot.shutdown();}
                }
            };
            worker.setDaemon(true);worker.start();
            out.log(what + " listening on port " + port + " (experiment)");
            while (true) slot.offer(s.accept(),VsChannel.currentEpoch());
        } catch (Throwable t) {
            out.log(what + " listener stopped: " + t.getClass().getSimpleName());
        }finally{slot.shutdown();}
    }

    void drain(AuxiliarySocketSlot.Connection connection) {
        Socket sock=connection.socket;
        VsChannel.Epoch accepted=connection.accepted;
        long total = 0;
        long start = System.nanoTime()/1000000L,last=start;
        VsChannel.Epoch attached=accepted.active?accepted:null;
        out.log("[cluster-sink] connection opened");
        try {
            InputStream in = sock.getInputStream();
            byte[] buf = new byte[64 * 1024];
            int n;
            while (slot.valid(connection)&&(n = in.read(buf)) > 0) {
                total += n;
                if(!slot.valid(connection))break;
                long now=System.nanoTime()/1000000L;
                // Never stall startup waiting for DiPO; resolve only the original
                // accept epoch or its immediately following start.
                if(attached==null)attached=VsChannel.resolveEpoch(accepted,VsChannel.currentEpoch());
                if(attached!=null&&VsChannel.epochCurrent(attached)&&now-last>=5000){
                    out.owned(attached,"[cluster-sink] state=open rx_bytes="+total+" elapsed_ms="+(now-start));
                    last=now;
                }
            }
        } catch (Throwable t) {
            out.log("[cluster-sink] connection error");
        } finally {
            slot.finish(connection);
            if(attached!=null)out.owned(attached,"[cluster-sink] state=closed rx_bytes="+total+" elapsed_ms="+(System.nanoTime()/1000000L-start));
            else out.log("[cluster-sink] closed without session association");
        }
    }
}
