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
    static CarPlayIdentification registry() throws Exception {
        java.lang.reflect.Constructor<?> ctor=Class.forName("hmgapi.mods.wireless.IdentityRegistry").getDeclaredConstructor();
        ctor.setAccessible(true);
        return (CarPlayIdentification)ctor.newInstance();
    }
    static Object registryValue(CarPlayIdentification registry,String method) throws Exception {
        java.lang.reflect.Method m=registry.getClass().getDeclaredMethod(method);
        m.setAccessible(true);
        return m.invoke(registry);
    }
    static void realRegistryOrder(boolean vehicleFirst) throws Exception {
        ModContext dipo=new ModContext(),iap2=new ModContext();
        CarPlayIdentification dipoRegistry=registry(),r=registry();
        dipo.service=dipoRegistry;
        iap2.service=r;
        ThemeContribution display=new ThemeContribution(),identity=new ThemeContribution();
        check(display.available(dipo),"DiPO API shape available before iAP2 identity");
        check(dipoRegistry.identityStatus().readiness==CarPlayIdentification.Readiness.UNAVAILABLE,
                "DiPO does not require or mutate process-local native readiness");
        CarPlayIdentification.VehicleIdentity v=new CarPlayIdentification.VehicleIdentity("Kia K5",
                CarPlayIdentification.VehicleIdentity.ENGINE_GASOLINE,new CarPlayIdentification.Connector[0]);
        if(vehicleFirst)r.registerVehicle("wireless-carplay-aa",v);
        check(identity.register(iap2),"CPU theme contribution accepted");
        if(!vehicleFirst)r.registerVehicle("wireless-carplay-aa",v);
        long generation=r.identityStatus().generation;
        check(r.negotiationStatus().startRequested&&!r.negotiationStatus().themeBuilt,
                "StartSession requested is not native construction");
        check("44C9FA31EC:985:19.0".equals(((CarPlayIdentification.ThemeIdentity)registryValue(r,"theme")).encoded()),"legacy tuple");
        check(((CarPlayIdentification.VehicleIdentity)registryValue(r,"vehicle")).engineType==v.engineType,"gasoline retained");
        check(identity.register(iap2)&&r.identityStatus().generation==generation,"duplicate registration must not invalidate generation");
        iap2.sidebars=false;
        check(!identity.register(iap2)&&registryValue(r,"theme")==null&&!r.negotiationStatus().startRequested,
                "Sidebars off withdraws only theme and StartSession");
        check(registryValue(r,"vehicle")!=null&&r.identityStatus().generation>generation,"gasoline survives theme withdrawal");
        check(dipoRegistry.identityStatus().generation==0,"separate process registry unaffected");
        iap2.sidebars=true;
        check(identity.register(iap2)&&r.negotiationStatus().startRequested,"re-enable registers exact tuple");
        check(identity.unregister(iap2),"cleanup");
    }
    public static void main(String[] args) throws Exception {
        realRegistryOrder(true);
        realRegistryOrder(false);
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
