package ioniq6.cpclimate;
import java.util.*;
public final class SxmCatalogTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        SxmCatalog c=new SxmCatalog();c.prepare(1,100);
        check(c.request(1,101)&&!c.request(1,30100)&&c.request(1,30101)&&!c.request(1,60101),"bounded requests");
        SxmCatalog.Row a=new SxmCatalog.Row(10,900,1,0,"Station");
        SxmCatalog.Row b=new SxmCatalog.Row(11,901,1,0,"Other");
        SxmCatalog.Row denied=new SxmCatalog.Row(11,901,0,0,"Other");
        SxmCatalog.Row conflict=new SxmCatalog.Row(12,999,1,0,"Conflict");
        check(c.accept(1,40000,40001,new SxmCatalog.Row[]{a,b,denied,conflict,new SxmCatalog.Row(12,888,1,0,"Conflict")}),"snapshot");
        check(c.items(1).size()==1&&c.row(1,10).service==900,"deny conflicting or unsubscribed");
        check("sxm:10".equals(((Map<?,?>)c.items(1).get(0)).get("identifier")),"opaque identifier");
        check(c.authorizes(1,a)&&!c.authorizes(2,a)&&!c.authorizes(1,b),"generation/catalog authorization");
        check(!c.authorizes(1,new SxmCatalog.Row(10,999,1,0,"Changed")),"service mismatch cannot tune");
        for(int sub=-1;sub<=2;sub++)for(int skip=-1;skip<=2;skip++)for(int lock=-1;lock<=2;lock++)
            check(SxmCatalog.liveAuthorized(sub,skip,lock)==(sub==1&&skip==0&&lock==0),"live authorization fails closed");
        check(SxmCatalog.parse("sxm:10")==10&&SxmCatalog.parse("10")==-1&&SxmCatalog.parse("sxm:010")==-1,"strict parser");
        check(!c.accept(1,40002,40003,new SxmCatalog.Row[0])&&c.items(1).size()==1,"transient empty retained");
        check(!c.accept(1,39999,40004,new SxmCatalog.Row[]{b}),"out of order rejected");
        SxmLive live=new SxmLive();live.channel(1,10,40005);
        check(!live.receive(1,10,900,"Station","Old","",40004,40006),"old live callback");
        check(live.receive(1,10,900,"Station","Song","Artist",40006,40007),"matching current channel");
        Map<Long,Object> values=new HashMap<Long,Object>();live.publish(values,1,10,a);
        check("Song".equals(values.get(4355L))&&"Artist".equals(values.get(4356L)),"live metadata separate from catalog");
        values.clear();live.publish(values,1,10,null);
        check(values.isEmpty(),"no uncorrelated live metadata");
        live.publish(values,1,10,new SxmCatalog.Row(11,900,1,0,"Different"));
        check(values.isEmpty(),"different ID cannot authorize metadata");
        live.publish(values,1,10,new SxmCatalog.Row(10,900,0,0,"Denied"));
        check(values.isEmpty(),"ineligible catalog cannot authorize metadata");
        check(DiagnosticEvent.from("[radio-sxm] opaqueID=10 serviceID=900 display_number=25")!=null,"numeric association retained");
        byte[] png={(byte)137,80,78,71,13,10,26,10};
        check(!live.artwork(1,10,null,png,40007,40008),"art requires current catalog");
        check(!live.artwork(1,11,b,png,40007,40008),"foreign channel art rejected");
        check(!live.artwork(1,10,a,png,40005,40008),"art predating live service rejected");
        check(live.artwork(1,10,a,png,40007,40008),"current channel art");
        png[0]=0;
        values.clear();live.publish(values,1,10,a);
        check(((byte[])values.get(4358L))[0]==(byte)137,"artwork defensively copied");
        values.clear();live.publish(values,1,10,new SxmCatalog.Row(10,999,1,0,"Other"));
        check(values.isEmpty(),"service mismatch");
        check(live.receive(1,10,999,"Changed","New","",40008,40009),"same ID changed service");
        values.clear();live.publish(values,1,10,new SxmCatalog.Row(10,999,1,0,"Other"));
        check(!values.containsKey(4358L),"changed service clears artwork");
        live.channel(1,11,40010);check(!live.receive(1,10,900,"Station","Old","",40011,40012),"stale channel");
        c.prepare(2,50000);check(c.items(2).isEmpty()&&c.request(2,50001),"session reset");
        check(!c.accept(2,49999,50001,new SxmCatalog.Row[]{a}),"pre-session event rejected");
        System.out.println("SxmCatalogTest passed");
    }
}
