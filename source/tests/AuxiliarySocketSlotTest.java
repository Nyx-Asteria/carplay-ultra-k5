package ioniq6.cpclimate;
import java.net.Socket;
public final class AuxiliarySocketSlotTest{
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        AuxiliarySocketSlot slot=new AuxiliarySocketSlot();
        VsChannel.publishEpoch(10,false);
        Socket early=new Socket();
        slot.offer(early,VsChannel.currentEpoch());
        AuxiliarySocketSlot.Connection first=slot.take();
        check(slot.valid(first),"early negotiation before start");
        VsChannel.publishEpoch(11,true);slot.retireStale();
        check(slot.valid(first),"early connection retained into immediate start");
        Socket second=new Socket(),third=new Socket();
        slot.offer(second,VsChannel.currentEpoch());
        slot.offer(third,VsChannel.currentEpoch());
        check(early.isClosed()&&second.isClosed()&&!slot.valid(first),"replaced active and pending closed");
        AuxiliarySocketSlot.Connection current=slot.take();
        check(current.socket==third&&slot.valid(current),"only latest pending");
        slot.finish(first);
        check(slot.valid(current),"old worker cannot clear replacement");
        VsChannel.publishEpoch(12,false);slot.retireStale();
        check(third.isClosed()&&!slot.valid(current),"finalization retires old socket");
        VsChannel.publishEpoch(13,true);
        check(!slot.valid(first)&&!slot.valid(current),"no session resurrection");
        Socket last=new Socket();slot.offer(last,VsChannel.currentEpoch());
        slot.shutdown();
        check(last.isClosed()&&slot.take()==null,"shutdown releases pending");
        Socket rejected=new Socket();slot.offer(rejected,VsChannel.currentEpoch());
        check(rejected.isClosed(),"stopped slot refuses socket");
        System.out.println("AuxiliarySocketSlotTest passed");
    }
}
