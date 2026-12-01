package ioniq6.cpclimate;

import java.io.File;
import java.util.concurrent.CountDownLatch;

/**
 * Host test: the iPhone opens both vehicle state lanes within milliseconds; both must answer from
 * one VehicleState (two fresh ones left the phone's subscriptions on a state the car no longer fed:
 * CarPlay froze at its initial 70 °F and default vents, 2026-11-08).
 * usage: SessionPairTest <dir>
 */
public class SessionPairTest {
    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        VsChannel.Log quiet = new VsChannel.Log() {
            @Override
            public void log(String msg) {
            }
        };
        int fails = 0;
        VsChannel.publishEpoch(1,true);
        final VsChannel.Epoch epoch=VsChannel.currentEpoch();
        for (int round = 0; round < 500; round++) {
            final VehicleState[] state = new VehicleState[1];
            VsChannel[] lanes = new VsChannel[2];
            for (int lane = 0; lane < 2; lane++) lanes[lane] = new VsChannel(lane, dir, quiet, state, lanes);
            final CountDownLatch go = new CountDownLatch(1);
            final VehicleState[] seen = new VehicleState[2];
            Thread[] t = new Thread[2];
            for (int lane = 0; lane < 2; lane++) {
                final VsChannel ch = lanes[lane];
                final int l = lane;
                t[lane] = new Thread() {
                    @Override
                    public void run() {
                        try {
                            go.await();
                        } catch (InterruptedException e) {
                            return;
                        }
                        seen[l] = ch.startSession(epoch);
                    }
                };
                t[lane].start();
            }
            go.countDown();
            for (Thread x : t) x.join();
            if (seen[0] == null || seen[0] != seen[1] || state[0] != seen[0]) fails++;
        }
        System.out.println((fails == 0 ? "ok   " : "FAIL ") + "both lanes share one vehicle state in 500 simultaneous starts (" + fails + " split)");
        final VehicleState[] state = new VehicleState[1];
        VsChannel[] lanes = new VsChannel[2];
        for (int lane = 0; lane < 2; lane++) lanes[lane] = new VsChannel(lane, dir, quiet, state, lanes);
        VehicleState first=lanes[0].startSession(epoch);
        first.startedAt -= 60000;
        if (lanes[1].startSession(epoch)!=first) fails++;
        if (lanes[0].startSession(epoch)!=first) fails++;
        VsChannel.publishEpoch(2,false);
        VsChannel.Epoch idle=VsChannel.currentEpoch();
        if (lanes[1].startSession(epoch)!=null) fails++;
        VsChannel.publishEpoch(3,true);
        VsChannel.Epoch next=VsChannel.currentEpoch();
        if (VsChannel.resolveEpoch(idle,next)!=next || VsChannel.resolveEpoch(epoch,next)!=null) fails++;
        if (lanes[0].startSession(next)==first || state[0]==null) fails++;
        if (lanes[1].startSession(next)!=state[0]) fails++;
        VsChannel.publishEpoch(4,false);
        VsChannel.publishEpoch(5,true);
        if (VsChannel.resolveEpoch(idle,VsChannel.currentEpoch())!=null) fails++;
        System.out.println("Delayed second lane, same-lane reconnect, finalized epoch and new-session cases: "+(fails==0?"PASS":"FAIL"));
        System.exit(fails == 0 ? 0 : 1);
    }
}
