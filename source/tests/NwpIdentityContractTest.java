package ioniq6.cpclimate;

import java.lang.reflect.*;

public final class NwpIdentityContractTest {
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static Object get(Object registry,String name)throws Exception{
        Method m=registry.getClass().getDeclaredMethod(name);m.setAccessible(true);return m.invoke(registry);
    }
    public static void main(String[] args)throws Exception{
        Class<?> cls=Class.forName("hmgapi.mods.wireless.IdentityRegistry");
        Constructor<?> ctor=cls.getDeclaredConstructor();ctor.setAccessible(true);
        Object service=ctor.newInstance();
        String owner="nyx-carplay-ultra";
        check("nyx-wireless-projection".equals(ThemeContribution.PROVIDER),"new provider id");
        check(ThemeContribution.compatibleApi(null)==null,"missing provider rejected");
        boolean rejected=false;
        try{rejected=ThemeContribution.compatibleApi(new Object())==null;}catch(ClassNotFoundException e){rejected=true;}
        check(rejected,"foreign object rejected");
        Method removal=ThemeContribution.contribute(service,owner);
        Object value=get(service,"theme");
        check("44C9FA31EC:985:19.0".equals(value.getClass().getMethod("encoded").invoke(value)),"full tuple");
        check(Boolean.TRUE.equals(get(service,"themeSessionStart")),"historical request");
        check(get(service,"vehicle")==null,"no fabricated vehicle identity");
        ThemeContribution.contribute(service,owner);
        boolean conflict=false;
        try{ThemeContribution.contribute(service,"foreign");}catch(InvocationTargetException e){conflict=e.getCause() instanceof IllegalStateException;}
        check(conflict,"foreign owner rejected");
        removal.invoke(service,"foreign");
        check(Boolean.TRUE.equals(get(service,"themeSessionStart")),"foreign removal harmless");
        removal.invoke(service,owner);
        check(get(service,"theme")==null&&Boolean.FALSE.equals(get(service,"themeSessionStart")),"withdrawal clears request");
        System.out.println("NwpIdentityContractTest passed using pinned production registry");
    }
}
