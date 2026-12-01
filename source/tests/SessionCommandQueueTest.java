package ioniq6.cpclimate;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class SessionCommandQueueTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        VsChannel.Log log=new VsChannel.Log(){public void log(String m){}};
        VehicleState[] state=new VehicleState[1];
        VsChannel[] lanes=new VsChannel[2];
        lanes[0]=new VsChannel(0,new File("."),log,state,lanes);
        VsChannel.publishEpoch(1,true);
        VehicleState first=lanes[0].startSession(VsChannel.currentEpoch());
        SessionCommandQueue<Integer> queue=new SessionCommandQueue<Integer>(2,3);
        List<Integer> values=new ArrayList<Integer>(Arrays.asList(1,2,3));
        check(queue.offer(first,state,values),"admit complete batch");
        values.clear();
        check(queue.offer(first,state,Arrays.asList(4)),"second batch");
        check(!queue.offer(first,state,Arrays.asList(5)),"bounded queue rejects entire batch");
        SessionCommandQueue.Batch<Integer> batch=queue.take();
        check(batch.owner==first&&batch.commands.equals(Arrays.asList(1,2,3)),"immutable FIFO batch");
        check(!queue.offer(first,state,Arrays.asList(1,2,3,4)),"oversize batch");
        VsChannel.publishEpoch(2,false);
        check(!SessionCommandQueue.current(batch.owner,state),"in-flight batch invalidated between commands");
        check(!queue.offer(first,state,Arrays.asList(5)),"inactive admission");
        VsChannel.publishEpoch(3,true);
        VehicleState next=lanes[0].startSession(VsChannel.currentEpoch());
        check(!queue.offer(first,state,Arrays.asList(6)),"stale owner cannot acquire new epoch");
        check(queue.offer(next,state,Arrays.asList(7,8)),"new session purges stale backlog");
        batch=queue.take();
        check(batch.owner==next&&batch.commands.equals(Arrays.asList(7,8)),"only new work survives");
        check(SessionCommandQueue.current(next,state),"active owner");
        System.out.println("SessionCommandQueueTest passed");
    }
}
