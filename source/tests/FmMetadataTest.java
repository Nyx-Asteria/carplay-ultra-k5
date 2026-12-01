package ioniq6.cpclimate;
import java.util.*;
public final class FmMetadataTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        FmMetadata m=new FmMetadata();m.station(1,100300,2,3,100);
        m.text(1,100300,2,3,0,"Z100",99,120);
        check(m.name().isEmpty(),"pre-station callback rejected");
        m.text(1,100300,2,3,0,"Z100",101,120);
        m.text(1,100300,2,3,1,"Song",102,120);
        m.text(1,100300,2,3,1,"Old",101,120);
        Map<Long,Object> out=new HashMap<Long,Object>();m.publish(out,1,100300,2,3);
        check("Song".equals(out.get(4355L))&&"Z100".equals(m.name()),"title versus station name and order");
        byte[] png={(byte)137,80,78,71,13,10,26,10};
        m.artwork(1,100300,2,3,"x_10010.logo",png,103,120);
        out.clear();m.publish(out,1,100300,2,3);check(((byte[])out.get(4358L)).length==0,"foreign logo");
        m.artwork(1,100300,2,3,"x_10030.logo",png,104,120);
        png[0]=0;out.clear();m.publish(out,1,100300,2,3);check(((byte[])out.get(4358L))[0]==(byte)137,"copied logo");
        m.station(1,100300,2,4,200);
        check(m.name().isEmpty(),"new station token clears same frequency");
        m.text(1,100300,2,3,0,"Old",201,220);
        m.text(1,100300,2,4,0,"Delayed",201,2400);
        check(m.name().isEmpty(),"stale token or age rejected");
        m.station(2,100300,2,4,2500);
        m.text(1,100300,2,4,0,"Old session",2501,2520);
        check(m.name().isEmpty(),"old generation rejected");
        m.station(3,100300,1,1,3000);
        check(m.observeProgram(3,100300,1,1,1,3001,3002),"raw primary observed");
        m.text(3,100300,1,1,0,"Station",3001,3002);
        m.text(3,100300,1,1,1,"Primary track",3002,3003);
        check(m.observeProgram(3,100300,1,1,2,3003,3004),"same frequency raw program change");
        out.clear();m.publish(out,3,100300,1,1);
        check("Station".equals(out.get(4355L))&&"".equals(out.get(4356L)),"clear old program tracks, retain station name");
        check(!m.observeProgram(3,100300,1,1,1,3002,3004),"older program rejected");
        check(m.observeProgram(3,100300,1,1,1,3005,3006),"primary again");
        m.text(3,100300,1,1,1,"New",3006,3007);
        m.clearId3(3,100300,1,1,1,3007,3008);
        m.text(3,100300,1,1,1,"Old",3006,3008);
        out.clear();m.publish(out,3,100300,1,1);
        check("Station".equals(out.get(4355L)),"old tags cannot resurrect after clear");
        System.out.println("FmMetadataTest passed");
    }
}
