package ioniq6.cpclimate;
import java.util.*;
public final class VehiclePageOwnershipTest{
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        VehiclePage page=new VehiclePage();
        page.line("Vehicle","range","Fuel range","fuelpump");
        page.button("Head unit","home","Home","house");
        final long reading=page.item("range").valueIid(),button=page.item("home").valueIid();
        final VsChannel.Epoch[] seen=new VsChannel.Epoch[1];
        page.listener=new VehiclePage.Listener(){
            public void pressed(VsChannel.Epoch owner,String id){seen[0]=owner;}
            public void switched(VsChannel.Epoch owner,String id,boolean value){}
        };
        VsChannel.publishEpoch(1,true);VsChannel.Epoch first=VsChannel.currentEpoch();
        Map<String,Object> fresh=Collections.<String,Object>singletonMap("range","100 mi");
        check("100 mi".equals(page.update(first,fresh).get(reading)),"fresh reading");
        check(page.update(first,fresh).isEmpty(),"unchanged");
        Map<Long,Object> action=Collections.<Long,Object>singletonMap(button,1L);
        check(page.phoneWrote(first,action).get(button).equals(0L)&&seen[0]==first,"original button owner");
        VsChannel.publishEpoch(2,false);
        check(page.phoneWrote(first,action).isEmpty(),"ended action ignored");
        VsChannel.publishEpoch(3,true);VsChannel.Epoch next=VsChannel.currentEpoch();
        check(page.update(first,fresh).isEmpty(),"old read ignored");
        check("100 mi".equals(page.update(next,fresh).get(reading)),"same reading delivered in new session");
        check(page.phoneWrote(first,action).isEmpty()&&seen[0]==first,"stale button rejected");
        page.phoneWrote(next,action);check(seen[0]==next,"new owner delivered");
        System.out.println("VehiclePageOwnershipTest passed");
    }
}
