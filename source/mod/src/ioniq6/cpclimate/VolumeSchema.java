package ioniq6.cpclimate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Select only existing LIVI services; no invented characteristic identifiers.
 * Audio accessory 2304 and service layout from pinned volume.rs / VsData.
 * When vehicle integration is off, retain the read-only variant service only
 * when Ultra requests it. No climate, navigation, radio, settings or history.
 */
final class VolumeSchema {
    static final long AUDIO=2304, BODY=768, VARIANT=769, MUSIC_SERVICE=2316;
    static final long[] LIVE_VALUES={2306,2309,2311,2314,2321};
    static final class Result {
        final byte[] bytes;
        final Set<Long> characteristics;
        Result(byte[] bytes,Set<Long> characteristics){this.bytes=bytes;this.characteristics=characteristics;}
    }
    @SuppressWarnings("unchecked")
    static Result select(byte[] source,boolean vehicle,boolean volume,boolean variant) {
        Object decoded=OpackCodec.decode(source);
        if(!(decoded instanceof List))throw new IllegalArgumentException("accessories");
        List<Object> retained=new ArrayList<Object>();
        Set<Long> ids=new HashSet<Long>();
        boolean audioFound=false;
        for(Object entry:(List<?>)decoded) {
            Map<Object,Object> accessory=(Map<Object,Object>)entry;
            Long aid=OpackCodec.asLong(accessory.get("iid"));
            if(aid==null)throw new IllegalArgumentException("accessory iid");
            if(aid==AUDIO && !volume)continue;
            if(!vehicle && aid!=AUDIO && !(variant && aid==BODY))continue;
            List<Object> services=new ArrayList<Object>();
            for(Object svc:(List<?>)accessory.get("services")) {
                Map<Object,Object> service=(Map<Object,Object>)svc;
                Long sid=OpackCodec.asLong(service.get("iid"));
                if(sid==null)throw new IllegalArgumentException("service iid");
                if(!vehicle && aid==BODY && sid!=VARIANT)continue;
                // Separate music slider has no mapped K5 getter/setter in CarAudio.
                if(!vehicle && aid==AUDIO && sid==MUSIC_SERVICE)continue;
                for(Object item:(List<?>)service.get("characteristics")) {
                    Map<?,?> characteristic=(Map<?,?>)item;
                    Long iid=OpackCodec.asLong(characteristic.get("iid"));
                    if(iid==null||!ids.add(iid))throw new IllegalArgumentException("characteristic iid");
                    if(!vehicle && aid==BODY && Boolean.TRUE.equals(characteristic.get("writable")))
                        throw new IllegalArgumentException("writable variant");
                }
                services.add(service);
            }
            if(!services.isEmpty()) {
                accessory.put("services",services);
                retained.add(accessory);
                if(aid==AUDIO)audioFound=true;
            }
        }
        if(volume && !audioFound)throw new IllegalArgumentException("audio accessory missing");
        if(volume && !vehicle)for(long iid:LIVE_VALUES)
            if(!ids.contains(iid))throw new IllegalArgumentException("audio characteristic missing: "+iid);
        return new Result(OpackCodec.encode(retained),ids);
    }
}
