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
        System.out.println("FmMetadataTest passed");
    }
}
