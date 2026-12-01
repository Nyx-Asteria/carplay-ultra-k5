package ioniq6.cpclimate;

import java.util.*;

/** Session/station-scoped primary-program metadata. Local frequency attribution
 * remains observational: a delayed OEM callback can still report old content. */
final class FmMetadata {
    private long generation=-1,khz=-1,request=-1,station=-1,since=-1;
    private final long[] received={-1,-1,-1,-1,-1};
    private final String[] text={"","","",""};
    private byte[] art=new byte[0];
    private int program=-1;
    private long programAt=-1,rdsAt=-1;
    private String rds="";
    synchronized void station(long g,long f,long r,long s,long now){
        if(g==generation&&f==khz&&r==request&&s==station)return;
        generation=g;khz=f;request=r;station=s;since=now;
        Arrays.fill(received,-1);Arrays.fill(text,"");art=new byte[0];program=-1;programAt=-1;rdsAt=-1;rds="";
    }
    synchronized boolean current(long g,long f,long r,long s,long at,long now){
        return FmCatalog.valid(f)&&g==generation&&f==khz&&r==request&&s==station
                &&at>=since&&at<=now&&now-at<=2000;
    }
    /** Program is a raw OEM observation, not an Apple multicast mapping.
     * Reject old program events and clear old track data at a transition. */
    synchronized boolean observeProgram(long g,long f,long r,long s,int raw,long at,long now){
        if(raw<0||raw>255||!current(g,f,r,s,at,now)||at<programAt)return false;
        if(program!=raw){program=raw;clearTracks(at);}
        programAt=at;
        return true;
    }
    private void clearTracks(long at){
        for(int i=1;i<=3;i++)if(at>=received[i]){text[i]="";received[i]=at;}
    }
    synchronized void clearId3(long g,long f,long r,long s,int raw,long at,long now){
        if(current(g,f,r,s,at,now)&&raw==program&&at>=programAt)clearTracks(at);
    }
    synchronized void text(long g,long f,long r,long s,int field,String value,long at,long now){
        if(field<0||field>3||value==null||value.length()>256||!current(g,f,r,s,at,now)||at<received[field])return;
        received[field]=at;text[field]=value.trim();
    }
    static boolean logoMatches(String file,long f){
        return file!=null&&file.length()<=256&&file.toLowerCase(Locale.US).endsWith("_"+(f/10)+".logo");
    }
    static boolean supported(byte[] b){
        if(b==null||b.length<8||b.length>131072)return false;
        return ((b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10)
                ||((b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255);
    }
    synchronized void artwork(long g,long f,long r,long s,String file,byte[] bytes,long at,long now){
        if(!current(g,f,r,s,at,now)||at<received[4]||!logoMatches(file,f)||!supported(bytes))return;
        received[4]=at;art=bytes.clone();
    }
    // Accept only the exact known OEM FM raw-unit association; no alternative
    // units or PI-to-frequency arithmetic guessed if lookup fails.
    static boolean matchesRds(int callbackPi,int rowPi,long currentKhz,int rowRaw){
        return callbackPi>=0&&callbackPi<=65535&&callbackPi==rowPi
                &&FmCatalog.valid(currentKhz)&&rowRaw*10L==currentKhz;
    }
    synchronized boolean rds(long g,long f,long r,long s,String value,long at,long now){
        if(value==null||value.length()>256||!current(g,f,r,s,at,now)||at<rdsAt)return false;
        rdsAt=at;rds=value.trim();return true;
    }
    synchronized String name(){return text[0].isEmpty()?rds:text[0];}
    synchronized String name(long g,long f,long r,long s){
        return g==generation&&f==khz&&r==request&&s==station?name():"";
    }
    synchronized void publish(Map<Long,Object> values,long g,long f,long r,long s){
        if(g!=generation||f!=khz||r!=request||s!=station)return;
        if(!text[1].isEmpty())values.put(4355L,text[1]);
        else if(!name().isEmpty())values.put(4355L,name());
        values.put(4356L,text[2]);values.put(4357L,text[3]);values.put(4358L,art.clone());
    }
}
