package ioniq6.cpclimate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;

/** Bounded FIFO of whole command batches, retaining the originating VSP owner.
 * Admission is all-or-nothing; each command must be checked again before use.
 * No lock is held during Binder calls, so an already executing call cannot be canceled.
 */
final class SessionCommandQueue<T> {
    static final class Batch<T> {
        final VehicleState owner;
        final List<T> commands;
        Batch(VehicleState owner,List<T> commands) {
            this.owner=owner;
            this.commands=Collections.unmodifiableList(new ArrayList<T>(commands));
        }
    }
    private final ArrayBlockingQueue<Batch<T>> queue;
    private final int maxCommands;
    SessionCommandQueue(int capacity,int maxCommands) {
        queue=new ArrayBlockingQueue<Batch<T>>(capacity);
        if(maxCommands<1)throw new IllegalArgumentException("maxCommands");
        this.maxCommands=maxCommands;
    }
    static boolean current(VehicleState owner,VehicleState[] state) {
        synchronized(state) {
            return owner!=null && state[0]==owner && VsChannel.epochCurrent(owner.connectionEpoch);
        }
    }
    synchronized boolean offer(VehicleState owner,VehicleState[] state,List<T> commands) {
        if(!current(owner,state)||commands.isEmpty()||commands.size()>maxCommands)return false;
        // Remove stale backlog before admitting new-generation work.
        for(Batch<T> batch:queue)if(!current(batch.owner,state))queue.remove(batch);
        return queue.offer(new Batch<T>(owner,commands));
    }
    Batch<T> take()throws InterruptedException{return queue.take();}
}
