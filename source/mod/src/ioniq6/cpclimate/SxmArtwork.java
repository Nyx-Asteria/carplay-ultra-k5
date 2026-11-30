package ioniq6.cpclimate;
import java.io.*;

/** Only the OEM channel-art directory and bounded PNG/JPEG bytes. No URL,
 * recursive traversal, arbitrary path or filename logging. */
final class SxmArtwork{
    static byte[] read(File configuredRoot,String name)throws IOException{
        if(name==null||name.isEmpty()||name.length()>512)return null;
        File root=configuredRoot.getCanonicalFile();
        if(!root.isDirectory())return null;
        File file=new File(name);
        if(!file.isAbsolute())file=new File(root,name);
        File canonical=file.getCanonicalFile();
        if(!root.equals(canonical.getParentFile())||!canonical.equals(file.getAbsoluteFile())
            ||!canonical.isFile()||canonical.length()<8||canonical.length()>131072)return null;
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        InputStream in=new FileInputStream(canonical);
        try{
            byte[] buf=new byte[4096];int n;
            while((n=in.read(buf))!=-1){
                if(bytes.size()+n>131072)return null;
                bytes.write(buf,0,n);
            }
        }finally{in.close();}
        byte[] result=bytes.toByteArray();
        return FmMetadata.supported(result)?result:null;
    }
}
