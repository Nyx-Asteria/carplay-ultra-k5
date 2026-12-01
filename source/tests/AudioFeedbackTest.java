package ioniq6.cpclimate;
import java.util.*;

public final class AudioFeedbackTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static final VsChannel.Log QUIET=new VsChannel.Log(){public void log(String m){}};
    static Map<Long,Object> sample(long value){
        Map<Long,Object> result=new HashMap<Long,Object>();
        result.put(VehicleState.VOLUME,value);
        return result;
    }
    static Set<Long> none(){return Collections.<Long>emptySet();}
    static Object packetValue(VehicleState.Out packet,long iid){
        Object outer=OpackCodec.decode(packet.message);
        Object inner=OpackCodec.decode((byte[])VehicleState.get(outer,"pluginData"));
        check("updateNotify".equals(VehicleState.get(inner,"command")),"notification type");
        Map<?,?> values=(Map<?,?>)VehicleState.get(inner,"values");
        for(Map.Entry<?,?> entry:values.entrySet())
            if(Long.valueOf(iid).equals(OpackCodec.asLong(entry.getKey())))return entry.getValue();
        return null;
    }
    public static void main(String[] args){
        VehicleState vs=new VehicleState(QUIET);
        VehicleState.AudioFeedback feedback=vs.audioFeedback(sample(42),none());
        check(feedback.answers.isEmpty()&&feedback.observed.isEmpty(),"unsubscribed cannot establish readiness");
        vs.followed.add(VehicleState.VOLUME);
        feedback=vs.audioFeedback(sample(42),none());
        check(feedback.observed.contains(VehicleState.VOLUME)&&feedback.answers.size()==1,"cached equal value still sent initially");
        check(Long.valueOf(42).equals(OpackCodec.asLong(packetValue(feedback.answers.get(0),VehicleState.VOLUME))),"actual sampled volume");
        feedback=vs.audioFeedback(sample(42),feedback.observed);
        check(feedback.observed.contains(VehicleState.VOLUME)&&feedback.answers.isEmpty(),"steady sample creates no synthetic traffic");
        feedback=vs.audioFeedback(sample(43),feedback.observed);
        check(feedback.observed.contains(VehicleState.VOLUME)&&feedback.answers.size()==1,"changed volume notified");
        feedback=vs.audioFeedback(sample(43),none());
        check(feedback.answers.size()==1,"retry initial feedback after failed delivery");
        feedback=vs.audioFeedback(Collections.<Long,Object>emptyMap(),feedback.observed);
        check(feedback.observed.isEmpty(),"missing getter cannot retain readiness");
        VehicleState replacement=new VehicleState(QUIET);
        check(replacement.audioFeedback(sample(43),none()).observed.isEmpty(),"new session needs subscription");
        System.out.println("AudioFeedbackTest passed");
    }
}
