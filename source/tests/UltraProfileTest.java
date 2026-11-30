package ioniq6.cpclimate;

import java.io.File;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;

public final class UltraProfileTest {
    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
    static File file(File dir, String name) { return new File(dir, name); }
    static void value(File dir, String name, String expected) throws Exception {
        File f = file(dir, name);
        if (expected == null) check(!f.exists(), name + " must be absent");
        else check(expected.equals(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)),
                name + " unexpected value");
    }
    public static void main(String[] args) throws Exception {
        // Exhaustive six-input matrix: disabled/unsupported is Classic;
        // missing provider or disabled sidebars leaves generic cluster only.
        for (int bits = 0; bits < 64; bits++) {
            boolean target=(bits&1)!=0, enabled=(bits&2)!=0, ultra=(bits&4)!=0,
                    sidebars=(bits&8)!=0, provider=(bits&16)!=0, sync=(bits&32)!=0;
            UltraProfile p=UltraProfile.select(target,enabled,ultra,sidebars,provider,sync);
            int expected=target&&enabled&&ultra ? (sidebars&&provider ? 2 : 1) : 0;
            check(p.mode==expected,"mode matrix "+bits);
            check(p.sync==(expected==2&&sync),"sync matrix "+bits);
            check(UltraProfile.wantsIdentity(target,enabled,ultra,sidebars)==(target&&enabled&&ultra&&sidebars),
                    "identity matrix "+bits);
        }
        File dir=Files.createTempDirectory("ncpu-profile").toFile();
        File blocked=file(dir,"cpc-uisync"), child=file(blocked,"keep");
        try {
            for (String flag:new String[]{"cpc-wide","cpc-nocluster","cpc-sync-independent"})
                Files.write(file(dir,flag).toPath(),"1\n".getBytes(StandardCharsets.UTF_8));
            UltraProfile themed=UltraProfile.select(true,true,true,true,true,true);
            check(themed.publish(dir),"themed publish");
            value(dir,"cpc-ultra","2\n");
            value(dir,"cpc-uisync","1\n");
            for(String flag:new String[]{"cpc-version","cpc-extras","cpc-xfeat"})value(dir,flag,"1\n");
            value(dir,"cpc-feat",Long.toHexString(UltraProfile.LIVI_ALL)+"\n");
            for(String flag:new String[]{"cpc-wide","cpc-nocluster","cpc-sync-independent"})value(dir,flag,null);
            UltraProfile generic=UltraProfile.select(true,true,true,false,true,true);
            check(generic.publish(dir),"generic publish");
            value(dir,"cpc-ultra","1\n");
            value(dir,"cpc-uisync",null);
            value(dir,"cpc-version","1\n");
            UltraProfile classic=UltraProfile.select(true,true,false,true,true,true);
            check(classic.publish(dir),"classic publish");
            for(String flag:new String[]{"cpc-ultra","cpc-uisync","cpc-version","cpc-extras","cpc-feat","cpc-xfeat"})
                value(dir,flag,null);
            check(classic.publish(dir),"idempotent classic");
            check(blocked.mkdir()&&child.createNewFile(),"obstruction");
            check(!themed.publish(dir),"obstruction prevents patch");
            value(dir,"cpc-ultra",null);
            value(dir,"cpc-version",null);
            check(child.exists(),"unrelated obstruction retained");
            check(!classic.publish(dir),"stale flag cannot be cleared");
        } finally {
            child.delete();
            File[] files=dir.listFiles();
            if(files!=null)for(File f:files)f.delete();
            dir.delete();
        }
        System.out.println("UltraProfileTest: 64 combinations and publication transitions passed");
    }
}
