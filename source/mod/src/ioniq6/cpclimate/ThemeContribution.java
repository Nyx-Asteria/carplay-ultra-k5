package ioniq6.cpclimate;

import hmgapi.hook.ModContext;
import java.lang.reflect.Method;

/**
 * Theme-only consumer of Open-HMG wireless CarPlay's shared identity API v2.
 * No EV identity, native recipe, or copy of the provider API is shipped here.
 * Registry acceptance is not proof that native identification was armed.
 */
final class ThemeContribution {
    static final String PROVIDER = "nyx-wireless-projection";
    private static final String API = "hmgapi.mods.wireless.api.CarPlayIdentification";
    private static final String SERVICE = "carplay-identification";

    /** The real NWP API is loaded from the provider's class loader; never
     * bundle its classes in NCPU. Original RC6 request policy stays true. */
    static Class<?> compatibleApi(Object service) throws Exception {
        if (service == null) return null;
        Class<?> api = Class.forName(API, false, service.getClass().getClassLoader());
        return api.isInstance(service) && api.getField("API_VERSION").getInt(null) == 2 ? api : null;
    }

    static Method contribute(Object service,String owner) throws Exception {
        Class<?> api=compatibleApi(service);
        if(api==null)throw new IllegalArgumentException("incompatible identity API");
        Class<?> theme=Class.forName(API+"$ThemeIdentity",false,api.getClassLoader());
        Object value=theme.getConstructor(String.class,long.class,String.class)
                .newInstance("44C9FA31EC",985L,"19.0");
        Method removal=api.getMethod("removeTheme",String.class);
        // NWP 1.0 contract explicitly includes the original optional overload.
        api.getMethod("registerTheme",String.class,theme,boolean.class)
                .invoke(service,owner,value,true);
        return removal;
    }
    private Object registered;
    private Method remove;

    boolean available(ModContext mod) {
        try {
            Object service = mod.use(PROVIDER, SERVICE);
            if (service == null) { mod.log("[theme] provider not published"); return false; }
            return compatibleApi(service) != null;
        } catch (Throwable t) { mod.log("[theme] capability probe failed: "+t.getClass().getSimpleName()); return false; }
    }

    synchronized boolean register(ModContext mod) {
        if (registered != null) return true;
        try {
            Object service = mod.use(PROVIDER, SERVICE);
            if (service == null) { mod.log("[theme] shared identity service unavailable"); return false; }
            Method unregister = contribute(service,mod.id);
            mod.log("[theme] original API v2 CarPlayStartSession requested=true (provider native result unverified)");
            registered = service;
            remove = unregister;
            mod.log("Ultra theme contribution accepted by registry (native activation unverified)");
            return true;
        } catch (Exception e) {
            mod.log("Ultra theme contribution unavailable: "+e.getClass().getSimpleName());
            return false;
        } catch (LinkageError e) {
            mod.log("Ultra theme API linkage unavailable: "+e.getClass().getSimpleName());
            return false;
        }
    }

    synchronized boolean unregister(ModContext mod) {
        if (registered == null) return true;
        try {
            remove.invoke(registered, mod.id);
            registered = null;
            remove = null;
            mod.log("[theme] contribution withdrawn");
            return true;
        } catch (Exception e) {
            mod.log("Ultra theme withdrawal failed: "+e.getClass().getSimpleName());
            return false;
        }
    }
}
