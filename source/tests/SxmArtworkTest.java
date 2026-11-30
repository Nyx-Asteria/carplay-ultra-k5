package ioniq6.cpclimate;
import java.io.*;
public final class SxmArtworkTest{
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static void write(File f,byte[] bytes)throws Exception{
        FileOutputStream out=new FileOutputStream(f);
        try{out.write(bytes);}finally{out.close();}
    }
    public static void main(String[] args)throws Exception{
        File base=File.createTempFile("ncpu-art-test","");check(base.delete()&&base.mkdir(),"temp root");
        try{
            File root=new File(base,"channelart");check(root.mkdir(),"art root");
            byte[] png={(byte)137,80,78,71,13,10,26,10};
            File good=new File(root,"I00000T00.png");write(good,png);
            File foreign=new File(base,"foreign.png");write(foreign,png);
            check(SxmArtwork.read(root,good.getName()).length==8,"relative art");
            check(SxmArtwork.read(root,good.getAbsolutePath()).length==8,"absolute art in OEM root");
            check(SxmArtwork.read(root,"../foreign.png")==null,"traversal rejected");
            check(SxmArtwork.read(root,foreign.getAbsolutePath())==null,"outside root rejected");
            check(SxmArtwork.read(root,"../channelart/I00000T00.png")==null,"noncanonical name rejected");
            File bad=new File(root,"bad.png");write(bad,new byte[8]);
            check(SxmArtwork.read(root,bad.getName())==null,"not image");
            write(bad,new byte[131073]);check(SxmArtwork.read(root,bad.getName())==null,"oversize");
            System.out.println("SxmArtworkTest passed");
        }finally{SessionLogWriter.delete(base);}
    }
}
