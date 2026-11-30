package ioniq6.cpclimate;
import hmgapi.mods.scaling.InfoOwnership;
/** Exercise actual frozen PPS ownership policy, not a local copy. */
public final class PpsOwnershipContractTest {
    public static void main(String[] args)throws Exception{
        for(int bits=0;bits<32;bits++){
            final boolean enabled=(bits&1)!=0,pps=(bits&2)!=0;
            boolean vehicle=(bits&4)!=0,volume=(bits&8)!=0,ultra=(bits&16)!=0;
            boolean defers=InfoOwnership.hasOwner(new InfoOwnership.EnabledMods(){
                public boolean enabled(String id){return enabled&&"nyx-carplay-ultra".equals(id);}
            });
            int mode=StableRuntime.mode(true,enabled,vehicle,volume,ultra);
            boolean ncpuNative=mode!=StableRuntime.STOCK,ppsNative=pps&&!defers;
            if(defers!=ncpuNative||ncpuNative&&ppsNative||pps&&!(ncpuNative||ppsNative))
                throw new AssertionError("INFO ownership conflict or gap "+bits);
            if(enabled&&!vehicle&&!volume&&!ultra&&mode!=StableRuntime.SCALE_ONLY)
                throw new AssertionError("missing minimal host");
        }
        System.out.println("PpsOwnershipContractTest passed using pinned PPS ownership");
    }
}
