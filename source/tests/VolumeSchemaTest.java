package ioniq6.cpclimate;
import java.util.*;

public final class VolumeSchemaTest {
    static void check(boolean ok,String what){if(!ok)throw new AssertionError(what);}
    static final VsChannel.Log QUIET=new VsChannel.Log(){public void log(String m){}};
    static Object request(VehicleState vs,String command,Object values){
        List<VehicleState.Out> answer=vs.handle(0,VehicleState.wrap(VehicleState.dict("command",command,"transactionID",1L,"values",values)));
        check(answer.size()>=1,"response");
        Object outer=OpackCodec.decode(answer.get(0).message);
        return OpackCodec.decode((byte[])VehicleState.get(outer,"pluginData"));
    }
    static Set<Long> accessoryIds(VehicleState vs){
        Map<?,?> payload=(Map<?,?>)VehicleState.get(request(vs,"configRequest",null),"values");
        Set<Long> ids=new HashSet<Long>();
        for(Object item:(List<?>)payload.get("accessories"))ids.add(OpackCodec.asLong(((Map<?,?>)item).get("iid")));
        return ids;
    }
    public static void main(String[] args){
        VehicleState.climateEnabled=false;VehicleState.volumeEnabled=true;VehicleState.variant="";
        VehicleState only=new VehicleState(QUIET);
        check(accessoryIds(only).equals(Collections.singleton(2304L)),"Classic volume-only schema");
        check(!only.values.containsKey(2306L),"no simulated starting volume");
        check(!only.values.containsKey(520L)&&!only.values.containsKey(2317L),"no climate or unmapped music slider");
        Object response=request(only,"writeRequest",VehicleState.dict(520L,22L,2317L,50L));
        check(((Map<?,?>)VehicleState.get(response,"errors")).size()==2,"unsupported writes refused");
        only.fromCar(Collections.<Long,Object>singletonMap(520L,23L));
        check(!only.values.containsKey(520L),"unsupported feedback ignored");
        request(only,"registerRequest",Arrays.asList(2306L,520L,3586L));
        check(only.followed.equals(new TreeSet<Long>(Collections.singleton(2306L))),"only advertised characteristic subscribed");
        VehicleState.AudioFeedback f=only.audioFeedback(Collections.<Long,Object>singletonMap(2306L,42L),Collections.<Long>emptySet());
        check(f.answers.size()==1&&f.observed.contains(2306L),"real volume feedback");
        VehicleState.variant="DBX";
        VehicleState themed=new VehicleState(QUIET);
        check(accessoryIds(themed).equals(new HashSet<Long>(Arrays.asList(768L,2304L))),"Ultra volume plus variant");
        VehicleState.volumeEnabled=false;
        check(accessoryIds(new VehicleState(QUIET)).equals(Collections.singleton(768L)),"Ultra variant only");
        VehicleState.variant="";
        check(accessoryIds(new VehicleState(QUIET)).isEmpty(),"no vehicle/volume or variant");
        VehicleState.climateEnabled=true;
        VehicleState noVolume=new VehicleState(QUIET);
        check(!accessoryIds(noVolume).contains(2304L)&&!noVolume.values.containsKey(2306L),"vehicle profile without volume");
        check(noVolume.values.containsKey(520L),"climate retained");
        VehicleState.volumeEnabled=true;
        check(accessoryIds(new VehicleState(QUIET)).contains(2304L),"full profile retained");
        System.out.println("VolumeSchemaTest passed");
    }
}
