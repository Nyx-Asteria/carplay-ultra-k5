package ioniq6.cpclimate;
final class SxmLive {
    private long generation=-1,since=-1,received=-1;
    private int id=-1,service=-1;
    private String name="",title="",artist="";
    synchronized void channel(long g,int i,long at){
        if(g==generation&&i==id)return;
        generation=g;id=i;since=at;received=-1;service=-1;name=title=artist="";
    }
    synchronized boolean receive(long g,int i,int s,String n,String t,String a,long at,long now){
        if(g!=generation||i!=id||i<0||s<0||at<since||at<received||at>now||now-at>2000)return false;
        received=at;service=s;name=SxmCatalog.bounded(n);title=SxmCatalog.bounded(t);artist=SxmCatalog.bounded(a);return true;
    }
    synchronized void publish(java.util.Map<Long,Object> values,long g,int i,SxmCatalog.Row row){
        if(g!=generation||i!=id||received<0||(row!=null&&service!=row.service))return;
        if(!title.isEmpty())values.put(4355L,title);
        else if(!name.isEmpty())values.put(4355L,name);
        values.put(4356L,artist);
    }
}
