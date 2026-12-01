package ioniq6.cpclimate;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.List;

/**
 * The uiSync experiment: the native SETUP handler sends the phone's uiSync data stream (type 130,
 * clientTypeUUID 07D9F906-…) here, with its keys in files/cpc-vs-3.key. Decrypted like the iAP
 * stream (a duplex tunnel, LIVI iap_tunnel.rs): every package body that isn't a reply is a uiSync
 * message for UiSync, whose answers go back as async 'cmnd' packages.
 */
final class UiSyncChannel extends Thread {
    static final int PORT = 7135;
    static final String KEYS = "cpc-vs-3.key";
    private final AuxiliarySocketSlot slot=new AuxiliarySocketSlot();
    void retireStale(){slot.retireStale();}

    final File dir;
    final VsChannel.Log out;
    final UiSync sync;

    UiSyncChannel(File dir, VsChannel.Log out, UiSync.Layout layout) {
        super("cp-climate-uisync");
        this.dir = dir;
        this.out = out;
        sync = new UiSync(new File(dir, "cpc-theme-preferences.properties"), true);
        sync.wanted = layout;
        setDaemon(true);
    }

    @Override
    public void run() {
        try {
            ServerSocket s = new ServerSocket();
            s.setReuseAddress(true);
            s.bind(new InetSocketAddress(PORT));
            Thread worker=new Thread("ncpu-uisync-worker"){
                public void run(){
                    try{
                        AuxiliarySocketSlot.Connection connection;
                        while((connection=slot.take())!=null)serve(connection);
                    }catch(InterruptedException e){Thread.currentThread().interrupt();}
                    finally{slot.shutdown();}
                }
            };
            worker.setDaemon(true);worker.start();
            out.log("[ui-sync] listener ready");
            while (true) slot.offer(s.accept(),VsChannel.currentEpoch());
        } catch (Throwable t) {
            out.log("[ui-sync] listener stopped");
        }finally{slot.shutdown();}
    }

    void serve(AuxiliarySocketSlot.Connection connection) {
        Socket sock=connection.socket;
        out.log("[ui-sync] connection opened");
        int packages=0, replies=0, malformed=0;
        long bytes=0;
        try {
            if(!slot.valid(connection))return;
            byte[] keys = IapChannel.readKeys(dir, KEYS);
            if (keys == null) {
                out.log("[ui-sync] missing keys; closed");
                return;
            }
            byte[] rd = new byte[32], wr = new byte[32];
            System.arraycopy(keys, 8, rd, 0, 32);
            System.arraycopy(keys, 40, wr, 0, 32);
            ChaChaPoly cipher = new ChaChaPoly(rd, wr);
            InputStream in = sock.getInputStream();
            VsChannel.Writer w = new VsChannel.Writer(sock, sock.getOutputStream(), cipher);
            synchronized (sync) {
                if(!slot.valid(connection))return;
                sync.reopen();
            }
            byte[] sealed = new byte[64 * 1024];
            int have = 0;
            ByteArrayOutputStream plain = new ByteArrayOutputStream();
            while (slot.valid(connection)) {
                if (have == sealed.length) {
                    if(sealed.length>=128*1024){out.log("[ui-sync] frame buffer limit; closed");return;}
                    sealed = java.util.Arrays.copyOf(sealed, sealed.length * 2);
                }
                int n = in.read(sealed, have, sealed.length - have);
                if (n < 0 || !slot.valid(connection)) break;
                bytes+=n;
                have += n;
                int used = cipher.open(sealed, have, plain);
                if (used < 0) {
                    out.log("[ui-sync] authentication failed; closed");
                    return;
                }
                System.arraycopy(sealed, used, sealed, 0, have - used);
                have -= used;
                byte[] p = plain.toByteArray();
                int at = 0;
                while (p.length - at >= VsChannel.HEADER) {
                    int size = VsChannel.be32(p, at);
                    if (size < VsChannel.HEADER || size > VsChannel.MAX_PACKAGE) {
                        out.log("[ui-sync] invalid package size; closed");
                        return;
                    }
                    if (p.length - at < size) break;
                    int kind = VsChannel.be32(p, at + 4);
                    long token = (long) VsChannel.be32(p, at + 20) << 32 | (VsChannel.be32(p, at + 24) & 0xffffffffL);
                    int len = size - VsChannel.HEADER;
                    if(!slot.valid(connection))return;
                    packages++;
                    if (kind == VsChannel.SYNC) w.send(VsChannel.pack(VsChannel.REPLY, 0, token, new byte[0]));
                    if (kind != VsChannel.REPLY && len > 0) {
                        byte[] body = java.util.Arrays.copyOfRange(p, at + VsChannel.HEADER, at + size);
                        List<byte[]> answers;
                        synchronized (sync) {
                            if(!slot.valid(connection))return;
                            try {
                                answers = sync.handle(body);
                            } catch (IllegalArgumentException e) {
                                answers = java.util.Collections.emptyList();
                                malformed++;
                            }
                            sync.choices.clear();
                        }
                        for (byte[] a : answers) {
                            if(!slot.valid(connection))return;
                            w.send(VsChannel.pack(VsChannel.ASYNC, VsChannel.COMMAND, 0, a));
                            replies++;
                        }
                    }
                    at += size;
                }
                plain.reset();
                plain.write(p, at, p.length - at);
            }
        } catch (Throwable t) {
            out.log("[ui-sync] connection error");
        } finally {
            out.log("[ui-sync] closed packages="+packages+" replies="+replies+" malformed="+malformed+" rx_bytes="+bytes);
            slot.finish(connection);
        }
    }
}
