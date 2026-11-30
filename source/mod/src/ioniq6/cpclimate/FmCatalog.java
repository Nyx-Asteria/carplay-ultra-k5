package ioniq6.cpclimate;

import java.util.*;

/** Read-only session-local catalog. A cached empty scan is not evidence
 * that a previously observed station disappeared. No scan/tune methods. */
final class FmCatalog {
    private long generation=-1;
    private long lastPoll=-1;
    private final TreeSet<Long> cached=new TreeSet<Long>();
    private final TreeMap<Long,String> observed=new TreeMap<Long,String>();
    static boolean valid(long khz){return khz>=87900&&khz<=107900&&(khz-87900)%200==0;}
    void reset(long next){
        generation=next;lastPoll=-1;cached.clear();observed.clear();
    }
    void prepare(long next,boolean enabled){
        if(!enabled||generation!=next)reset(next);
    }
    boolean shouldPoll(long now){
        if(lastPoll>=0&&now-lastPoll<15000)return false;
        lastPoll=now;return true;
    }
    void observe(long khz,String name){
        if(!valid(khz))return;
        if(name!=null&&!name.trim().isEmpty()&&name.length()<=256)observed.put(khz,name.trim());
        else if(!observed.containsKey(khz))observed.put(khz,"");
    }
    void update(Collection<Long> next){
        TreeSet<Long> valid=new TreeSet<Long>();
        for(Long f:next)if(f!=null&&valid(f))valid.add(f);
        if(!valid.isEmpty()){cached.clear();cached.addAll(valid);}
    }
    List<Object> items(){
        TreeSet<Long> all=new TreeSet<Long>(cached);all.addAll(observed.keySet());
        List<Object> result=new ArrayList<Object>();
        for(long f:all){
            String label=observed.get(f);
            if(label==null||label.isEmpty())label=String.format(Locale.US,"%.1f MHz",f/1000.0);
            Map<String,Object> item=new LinkedHashMap<String,Object>();
            item.put("identifier",Long.toString(f));item.put("mediaItemName",label);
            item.put("mediaItemShortName",label);item.put("mediaItemType","fm");
            item.put("mediaItemCategory",0L);item.put("frequency",f);
            result.add(item);
        }
        return result;
    }
}
