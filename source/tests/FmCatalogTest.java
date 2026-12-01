package ioniq6.cpclimate;
import java.util.*;
public final class FmCatalogTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        FmCatalog c=new FmCatalog();c.prepare(1,true);
        check(c.shouldPoll(0)&&!c.shouldPoll(14999)&&c.shouldPoll(15000),"bounded read cadence");
        c.update(Arrays.asList(87900L,87900L,88000L,107900L,108100L,null));
        c.observe(100300L,"Z100");c.observe(100300L,"");
        check(c.items().size()==3,"grid and dedup");
        check("Z100".equals(((Map<?,?>)c.items().get(1)).get("mediaItemName")),"observed name preserved");
        c.update(Collections.<Long>emptyList());check(c.items().size()==3,"empty scan preserves prior");
        c.update(Arrays.asList(90100L));check(c.items().size()==2,"fresh cache replaces old, observations retained");
        c.prepare(2,true);check(c.items().isEmpty()&&c.shouldPoll(16000),"session clears cache and timer");
        c.observe(90100L,null);c.prepare(2,false);check(c.items().isEmpty(),"disabled clears");
        check(FmCatalog.valid(87900)&&FmCatalog.valid(107900)&&!FmCatalog.valid(88000),"US grid");
        System.out.println("FmCatalogTest passed");
    }
}
