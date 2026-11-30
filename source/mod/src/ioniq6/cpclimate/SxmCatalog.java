package ioniq6.cpclimate;
import java.util.*;

/** OEM channel IDs are opaque. Service IDs are separate and neither is a
 * proven displayed channel number. Catalog snapshots never establish live title. */
final class SxmCatalog {
    static final int MAX=512;
    static final class Row {
        final int id,service,sub,skip;
        final String name;
        Row(int id,int service,int sub,int skip,String name){
            this.id=id;this.service=service;this.sub=sub;this.skip=skip;
            this.name=bounded(name);
        }
        boolean eligible(){return id>=0&&service>=0&&sub==1&&skip==0;}
    }
    static String bounded(String value){return value==null?"":value.substring(0,Math.min(128,value.length())).trim();}
    static String identifier(int id){return "sxm:"+id;}
    static int parse(String value){
        if(value==null||!value.startsWith("sxm:"))return -1;
        try{int n=Integer.parseInt(value.substring(4));return n>=0&&identifier(n).equals(value)?n:-1;}
        catch(NumberFormatException e){return -1;}
    }
    private final TreeMap<Integer,Row> records=new TreeMap<Integer,Row>();
    private long generation=-1,start=-1,last=-1,lastRequest=-1;
    private int attempts;
    private boolean full;
    synchronized void prepare(long g,long at){
        if(g==generation)return;
        generation=g;start=at;last=-1;lastRequest=-1;attempts=0;full=false;records.clear();
    }
    synchronized boolean request(long g,long now){
        if(g!=generation||full||attempts>=2||(lastRequest>=0&&now-lastRequest<30000))return false;
        attempts++;lastRequest=now;return true;
    }
    synchronized boolean fresh(long g,long at,long now){
        return g==generation&&start>=0&&at>=start&&at<=now&&now-at<=2000;
    }
    /** Full decoded snapshot, never a scan. Updates/removals are withheld until
     * their ordering/completeness is verified; a new full response supersedes. */
    synchronized boolean accept(long g,long at,long now,Row[] rows){
        if(!fresh(g,at,now)||at<last||rows==null||rows.length>MAX)return false;
        if(rows.length==0&&!records.isEmpty())return false;
        TreeMap<Integer,Row> next=new TreeMap<Integer,Row>();
        HashSet<Integer> denied=new HashSet<Integer>();
        for(Row row:rows){
            if(row==null||row.id<0)continue;
            if(!row.eligible()){denied.add(row.id);continue;}
            Row prior=next.get(row.id);
            if(prior!=null&&prior.service!=row.service)denied.add(row.id);
            else next.put(row.id,row);
        }
        for(Integer id:denied)next.remove(id);
        records.clear();records.putAll(next);last=at;full=rows.length>0;return true;
    }
    synchronized Row row(long g,int id){return g==generation?records.get(id):null;}
    synchronized boolean authorizes(long g,Row expected){
        Row current=expected==null?null:row(g,expected.id);
        return current!=null&&current.eligible()&&current.service==expected.service;
    }
    static boolean liveAuthorized(int subscribed,int skipped,int locked){
        return subscribed==1&&skipped==0&&locked==0;
    }
    synchronized List<Object> items(long g){
        List<Object> result=new ArrayList<Object>();
        if(g!=generation)return result;
        for(Row row:records.values()){
            String label=row.name.isEmpty()?"SiriusXM":row.name;
            Map<String,Object> item=new LinkedHashMap<String,Object>();
            item.put("identifier",identifier(row.id));item.put("mediaItemName",label);
            item.put("mediaItemShortName",label);item.put("mediaItemCategory",0L);
            result.add(item);
        }
        return result;
    }
}
