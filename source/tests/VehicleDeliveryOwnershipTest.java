package ioniq6.cpclimate;
import java.io.*;
import java.net.Socket;
import java.util.*;
public final class VehicleDeliveryOwnershipTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        VsChannel.Log log=new VsChannel.Log(){public void log(String m){}};
        VsChannel.publishEpoch(1,true);
        VehicleState[] state=new VehicleState[1];
        VsChannel[] lanes=new VsChannel[2];
        lanes[1]=new VsChannel(1,new File("."),log,state,lanes);
        VehicleState owner=lanes[1].startSession(VsChannel.currentEpoch());
        check(!lanes[1].deliverOwned(owner,Collections.<VehicleState.Out>emptyList()),"no writer");
        byte[] key=new byte[32];
        ByteArrayOutputStream original=new ByteArrayOutputStream();
        VsChannel.Writer captured=new VsChannel.Writer(new Socket(),original,new ChaChaPoly(key,key));
        check(VsChannel.sendCaptured(captured,new byte[]{1,2,3},log)&&original.size()>0,"captured writer receives payload");
        check(!VsChannel.sendCaptured(null,new byte[]{1},log),"absent fallback rejected");
        Socket replacement=new Socket();
        check(VsChannel.ownsConnection(owner,owner,captured.sock,captured.sock),"active connection accepted");
        check(!VsChannel.ownsConnection(owner,owner,captured.sock,replacement),"replaced socket rejected");
        VsChannel.publishEpoch(2,false);
        check(!VsChannel.ownsConnection(owner,owner,captured.sock,captured.sock),"ended epoch rejected");
        check(!lanes[1].deliverOwned(owner,Collections.<VehicleState.Out>emptyList()),"ended epoch cannot deliver");
        VsChannel.publishEpoch(3,true);
        VehicleState next=lanes[1].startSession(VsChannel.currentEpoch());
        check(next!=owner,"new state");
        check(!VsChannel.ownsConnection(owner,next,captured.sock,captured.sock),"old owner rejected");
        captured.sock.close();
        check(!VsChannel.sendCaptured(captured,new byte[]{1},log),"closed socket cannot deliver");
        replacement.close();
        check(CarPlayMedia.sessionCurrent(true,3,3,true),"manual control current");
        check(!CarPlayMedia.sessionCurrent(true,1,3,true),"reused service cannot own stale media command");
        check(!CarPlayMedia.sessionCurrent(true,3,3,false),"disconnected media command rejected");
        check(!CarPlayMedia.sessionCurrent(false,3,3,true),"replaced media owner rejected");
        System.out.println("VehicleDeliveryOwnershipTest passed");
    }
}
