package ioniq6.cpclimate;

import hmgapi.hook.ModContext;
import hmgapi.mods.wireless.api.CarPlayIdentification;

/** Exercises the real consumer with the pinned provider interface and fake settings/registry. */
public final class ThemeContributionLifecycleTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static final class Provider implements CarPlayIdentification {
        int registered, removed;
        boolean active, failRemove;
        Runnable duringRegister;
        public void registerTheme(String owner,ThemeIdentity theme){registerTheme(owner,theme,false);}
        public void registerTheme(String owner,ThemeIdentity theme,boolean start){
            check(start && "44C9FA31EC:985:19.0".equals(theme.encoded()),"theme unchanged");
            registered++; active=true;
            if(duringRegister!=null)duringRegister.run();
        }
        public void removeTheme(String owner){
            removed++;
            if(failRemove)throw new IllegalStateException("fake withdrawal failure");
            active=false;
        }
        public void registerVehicle(String owner,VehicleIdentity v){throw new AssertionError("vehicle ownership");}
        public void removeVehicle(String owner){throw new AssertionError("vehicle ownership");}
        public IdentityStatus identityStatus(){return new IdentityStatus(1,Readiness.REGISTERED,"test");}
        public NegotiationStatus negotiationStatus(){return new NegotiationStatus(1,false,false,true,false,false,false);}
    }
    public static void main(String[] args){
        ModContext m=new ModContext();
        ThemeContribution c=new ThemeContribution();
        Provider p=new Provider();
        m.service=p;
        m.enabled=false;
        check(!c.register(m)&&p.registered==0,"disabled initial admission");
        m.enabled=true;
        m.onLookup=()->m.sidebars=false;
        check(!c.register(m)&&p.registered==0,"disabled during lookup");
        m.onLookup=null; m.sidebars=true;
        p.duringRegister=()->m.ultra=false;
        check(!c.register(m)&&!p.active&&p.removed==1,"withdraw after callback disables Ultra");
        m.ultra=true; p.duringRegister=null;
        check(c.register(m)&&p.active&&p.registered==2,"re-enable");
        check(c.register(m)&&p.registered==2,"idempotent");
        m.sidebars=false;
        check(!c.register(m)&&!p.active&&p.removed==2,"confirmed owner disabled");
        m.sidebars=true;
        p.duringRegister=()->m.enabled=false; p.failRemove=true;
        check(!c.register(m)&&p.active,"withdraw failure must not report success");
        m.enabled=true; p.duringRegister=null;
        Provider next=new Provider();m.service=next;
        check(!c.register(m)&&next.registered==0,"uncertain owner blocks replacement");
        p.failRemove=false;
        check(c.register(m)&&!p.active&&next.active,"recover withdrawal then replace");
        check(c.unregister(m)&&!next.active,"cleanup");
        System.out.println("ThemeContributionLifecycleTest passed");
    }
}
