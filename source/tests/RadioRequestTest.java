package ioniq6.cpclimate;
public final class RadioRequestTest {
    public static void main(String[] args){
        for(long request=1;request<=3;request++)for(long station=1;station<=3;station++)
            if(K5Radio.currentRadioRequest(request,station,2,2)!=(request==2&&station==2))
                throw new AssertionError("request/station token mismatch");
        System.out.println("RadioRequestTest passed");
    }
}
