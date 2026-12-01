package ioniq6.cpclimate;

import java.net.Socket;

/** One worker and one replaceable pending socket per auxiliary stream.
 * An early SETUP may exchange data before DiPO start; it may subsequently
 * belong only to the immediately following active epoch, never a later one. */
final class AuxiliarySocketSlot {
    static final class Connection {
        final Socket socket;
        final VsChannel.Epoch accepted;
        Connection(Socket s,VsChannel.Epoch e){socket=s;accepted=e;}
    }
    private Connection current,pending;
    private boolean stopped;
    synchronized void offer(Socket sock,VsChannel.Epoch epoch){
        if(stopped){VsChannel.close(sock);return;}
        Connection old=current;
        current=pending=new Connection(sock,epoch);
        if(old!=null)VsChannel.close(old.socket);
        notifyAll();
    }
    synchronized Connection take() throws InterruptedException {
        while(pending==null&&!stopped)wait();
        Connection next=pending;pending=null;
        return next;
    }
    static boolean epochAllowed(VsChannel.Epoch accepted,VsChannel.Epoch now){
        return accepted!=null&&(accepted==now||VsChannel.resolveEpoch(accepted,now)!=null);
    }
    synchronized boolean valid(Connection c){
        return c!=null&&current==c&&!c.socket.isClosed()&&epochAllowed(c.accepted,VsChannel.currentEpoch());
    }
    synchronized void retireStale(){
        if(current!=null&&!epochAllowed(current.accepted,VsChannel.currentEpoch())){
            VsChannel.close(current.socket);current=null;pending=null;
        }
    }
    synchronized void finish(Connection c){
        VsChannel.close(c.socket);
        if(current==c){current=null;pending=null;}
    }
    synchronized void shutdown(){
        stopped=true;
        if(current!=null)VsChannel.close(current.socket);
        current=null;pending=null;notifyAll();
    }
}
