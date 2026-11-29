package ioniq6.cpclimate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Bounded, recent native events only; no protocol bodies. Caller serializes access. */
final class PreSessionEvents {
    static final long MAX_AGE_MS=120000;
    static final int LIMIT=256;
    static final class Event {
        final String message; final long at,sequence;
        Event(String message,long at,long sequence){this.message=message;this.at=at;this.sequence=sequence;}
    }
    private final ArrayDeque<Event> events=new ArrayDeque<Event>();
    private long sequence, reported;
    static boolean recent(long at,long now,long previousEnd){
        return at>previousEnd && at>=now-MAX_AGE_MS && at<=now+1000;
    }
    void add(String message,long at,long now,long previousEnd){
        if(!recent(at,now,previousEnd))return;
        if(events.size()>=LIMIT)events.removeFirst();
        events.addLast(new Event(SessionLogPolicy.sanitize(message),at,++sequence));
    }
    List<Event> snapshot(long now,long previousEnd){
        List<Event> result=new ArrayList<Event>();
        for(Event e:events)if(recent(e.at,now,previousEnd))result.add(e);
        return result;
    }
    /** New idle evidence only. Heartbeats alone must not generate disk reports.
     * Keep the rolling buffer intact for a later established session. */
    List<Event> checkpoint(long now,long previousEnd){
        List<Event> result=new ArrayList<Event>();
        boolean meaningful=false;
        for(Event e:events)if(e.sequence>reported&&recent(e.at,now,previousEnd)){
            result.add(e);
            if(!e.message.startsWith("[theme] negotiation snapshot "))meaningful=true;
        }
        reported=sequence;
        if(!meaningful)result.clear();
        return result;
    }
    List<Event> drain(long now,long previousEnd){
        List<Event> result=new ArrayList<Event>();
        reported=sequence;
        while(!events.isEmpty()){
            Event e=events.removeFirst();
            if(recent(e.at,now,previousEnd))result.add(e);
        }
        return result;
    }
}
