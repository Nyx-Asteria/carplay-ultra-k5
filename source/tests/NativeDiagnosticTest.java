package ioniq6.cpclimate;
import java.io.*;
import java.text.*;
import java.util.*;
public final class NativeDiagnosticTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args)throws Exception{
        long now=System.currentTimeMillis();
        String stamp=new SimpleDateFormat("MM-dd HH:mm:ss.SSS",Locale.US).format(new Date(now));
        String prefix=stamp+"  1234  567 I TccCarPlay: ";
        NativeDiagnosticLine line=NativeDiagnosticLine.parse(prefix+"cp-climate: NCPU INFO requested=2 applied=1 panels=2 scale=85",1234,now);
        check(line!=null&&line.message.contains("applied=1"),"actual profile");
        check(NativeDiagnosticLine.parse(prefix+"cp-climate: NCPU SETUP offered=31 enabled=15 count=8",1234,now)!=null,"feature masks");
        check(NativeDiagnosticLine.parse(prefix+"cp-climate: NCPU SETUP offered=255 enabled=15 count=8",1234,now)==null,"invalid mask");
        check(NativeDiagnosticLine.parse(prefix+"cp-climate: NCPU INFO requested=2 applied=1 panels=2 scale=85 secret",1234,now)==null,"extra payload rejected");
        check(NativeDiagnosticLine.parse(prefix+"Unsupported stream type 130",999,now)==null,"foreign pid");
        check(NativeDiagnosticLine.parse(prefix+"Unsupported stream type 130",1234,now+120001)==null,"stale line");
        check(NativeDiagnosticLine.parse(prefix+"Unsupported stream type 130",1234,now)!=null,"stream type only");
        check(NativeDiagnosticLine.parse(prefix+"phone body {token:abc}",1234,now)==null,"raw body rejected");
        StringBuilder big=new StringBuilder();for(int i=0;i<2000;i++)big.append('x');big.append("\nvalid\n");
        StringReader reader=new StringReader(big.toString());
        check("".equals(NativeDiagnosticCapture.boundedLine(reader)),"oversized line dropped");
        check("valid".equals(NativeDiagnosticCapture.boundedLine(reader)),"next line remains readable");
        check(NativeDiagnosticCapture.boundedLine(reader)==null,"EOF");
        System.out.println("NativeDiagnosticTest passed");
    }
}
