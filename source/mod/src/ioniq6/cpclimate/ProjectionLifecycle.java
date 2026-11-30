package ioniq6.cpclimate;

/** Service identity is only a partial lifecycle discriminator. A reused
 * service may deliver callbacks for distinct connections; don't deduplicate
 * starts solely by object identity. Caller serializes publication/actions. */
final class ProjectionLifecycle {
    private Object service;
    boolean start(Object next) {
        if(next==null)return false;
        service=next;
        return true;
    }
    boolean owns(Object candidate){return candidate!=null&&service==candidate;}
    boolean end(Object candidate){
        if(!owns(candidate))return false;
        service=null;
        return true;
    }
    Object clear(){Object old=service;service=null;return old;}
}
