package ioniq6.cpclimate;

public final class ClimateSnapshotTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        ClimateMap.Reading r=new ClimateMap.Reading();
        ClimateMap.TemperatureSample first=new ClimateMap.TemperatureSample(20,65535,21,70,65535,100);
        ClimateMap.TemperatureSample second=new ClimateMap.TemperatureSample(22,65535,23,73,255,200);
        r.applyTemperatureSample(first);
        check(r.driverC==20&&r.passengerC==21&&r.passengerF==70&&r.passengerState==65535,"first coherent snapshot");
        r.applyTemperatureSample(second);
        check(r.driverC==22&&r.passengerC==23&&r.passengerF==73&&r.passengerState==255&&r.temperatureSample.passenger.at==200,"second coherent snapshot");
        r.applyTemperatureSample(null);
        check(Float.isNaN(r.driverC)&&Float.isNaN(r.passengerF)&&r.passengerState==-1&&r.temperatureSample==null,"replacement service clears snapshot");
        SeatCommandTrace trace=new SeatCommandTrace();
        trace.accepted(0,8,2,1,200);
        check(trace.observeSample(0,8,1,199,210)==null,"pre-command poll not confirmation");
        check(trace.observeSample(0,8,1,201,220).text.contains("BCM matched"),"post-command poll confirms");
        System.out.println("ClimateSnapshotTest passed");
    }
}
