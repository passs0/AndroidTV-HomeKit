package uk.org.fancy.AndroidTvHomeKit.AndroidTv;

import android.content.Context;
import android.util.Base64;
import android.util.Log;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.Cipher;

public class LocalAdbController {
    private static final String TAG = "HomeKit:LocalAdb";
    private static final String HOST = "127.0.0.1";
    private static final int PORT = 5555;

    private static final int A_SYNC = 0x434e5953;
    private static final int A_CNXN = 0x4e584e43;
    private static final int A_OPEN = 0x4e45504f;
    private static final int A_OKAY = 0x59414b4f;
    private static final int A_CLSE = 0x45534c43;
    private static final int A_WRTE = 0x45545257;
    private static final int A_AUTH = 0x48545541;

    private static final int ADB_VERSION = 0x01000000;
    private static final int MAX_PAYLOAD = 256 * 1024;
    private static final int ADB_AUTH_TOKEN = 1;
    private static final int ADB_AUTH_SIGNATURE = 2;
    private static final int ADB_AUTH_RSAPUBLICKEY = 3;

    private static final byte[] SHA1_DIGEST_INFO_PREFIX = new byte[] {
        0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
        0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
    };

    public enum Status {
        DISCONNECTED,
        CONNECTING,
        WAITING_AUTHORIZATION,
        CONNECTED,
        ERROR
    }

    private final Context context;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Object writeLock = new Object();

    private volatile Status status = Status.DISCONNECTED;
    private volatile String lastError = "";
    private volatile boolean useFastInjector = false;
    private Socket socket;
    private OutputStream out;
    private int remoteShellId = 0;
    private final int localShellId = 1;
    private KeyPair keyPair;

    public LocalAdbController(Context context) {
        this.context = context.getApplicationContext();
        ensureKeyPair();
    }

    public Status getStatus() {
        return status;
    }

    public String getLastError() {
        return lastError;
    }

    public void connectAsync() {
        executor.execute(this::ensureConnected);
    }

    public void reconnectAsync() {
        executor.execute(() -> {
            closeQuietly();
            ensureConnected();
        });
    }

    public void sendKeyEvent(int keyCode) {
        executor.execute(() -> {
            if (!ensureConnected()) {
                Log.w(TAG, "Cannot send keyevent " + keyCode + ": ADB not connected (" + status + ")");
                return;
            }
            try {
                String cmd = useFastInjector ? (keyCode + "\n") : ("input keyevent " + keyCode + "\n");
                synchronized (writeLock) {
                    if (out != null && remoteShellId != 0) {
                        sendPacket(out, A_WRTE, localShellId, remoteShellId, cmd.getBytes(StandardCharsets.UTF_8));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error sending keyevent " + keyCode, e);
                closeQuietly();
                status = Status.ERROR;
                lastError = e.getMessage() != null ? e.getMessage() : e.toString();
            }
        });
    }

    public void sendText(String text) {
        if (text == null || text.isEmpty()) return;
        executor.execute(() -> {
            if (!ensureConnected()) {
                Log.w(TAG, "Cannot send text: ADB not connected (" + status + ")");
                return;
            }
            try {
                String cmd;
                if (useFastInjector) {
                    String b64 = Base64.encodeToString(text.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
                    cmd = "TEXT_B64:" + b64 + "\n";
                } else {
                    String escaped = text.replace("'", "'\\''").replace(" ", "%s");
                    cmd = "input text '" + escaped + "'\n";
                }
                synchronized (writeLock) {
                    if (out != null && remoteShellId != 0) {
                        sendPacket(out, A_WRTE, localShellId, remoteShellId, cmd.getBytes(StandardCharsets.UTF_8));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Error sending text", e);
                closeQuietly();
                status = Status.ERROR;
                lastError = e.getMessage() != null ? e.getMessage() : e.toString();
            }
        });
    }

    public void shutdown() {
        closeQuietly();
        executor.shutdownNow();
    }

    private boolean ensureConnected() {
        if (status == Status.CONNECTED && socket != null && !socket.isClosed() && remoteShellId != 0) {
            return true;
        }
        closeQuietly();
        status = Status.CONNECTING;
        lastError = "";

        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(HOST, PORT), 3000);
            s.setTcpNoDelay(true);
            s.setSoTimeout(15000);

            DataInputStream in = new DataInputStream(s.getInputStream());
            OutputStream os = s.getOutputStream();

            sendPacket(os, A_CNXN, ADB_VERSION, MAX_PAYLOAD, "host::\0".getBytes(StandardCharsets.UTF_8));

            boolean sentSignature = false;
            boolean connected = false;
            while (!connected) {
                AdbPacket pkt = readPacket(in);
                if (pkt.command == A_CNXN) {
                    connected = true;
                } else if (pkt.command == A_AUTH && pkt.arg0 == ADB_AUTH_TOKEN) {
                    if (!sentSignature) {
                        sentSignature = true;
                        byte[] sig = signToken(pkt.data, keyPair.getPrivate());
                        sendPacket(os, A_AUTH, ADB_AUTH_SIGNATURE, 0, sig);
                    } else {
                        status = Status.WAITING_AUTHORIZATION;
                        byte[] pub = encodeAdbPublicKey((RSAPublicKey) keyPair.getPublic());
                        sendPacket(os, A_AUTH, ADB_AUTH_RSAPUBLICKEY, 0, pub);
                        s.setSoTimeout(60000);
                    }
                } else {
                    throw new IOException("Unexpected ADB packet during handshake: 0x" + Integer.toHexString(pkt.command));
                }
            }

            s.setSoTimeout(0);
            sendPacket(os, A_OPEN, localShellId, 0, "shell:\0".getBytes(StandardCharsets.UTF_8));

            int rId = 0;
            while (rId == 0) {
                AdbPacket pkt = readPacket(in);
                if (pkt.command == A_OKAY && pkt.arg1 == localShellId) {
                    rId = pkt.arg0;
                } else if (pkt.command == A_CLSE) {
                    throw new IOException("ADB shell stream closed during open");
                }
            }

            synchronized (writeLock) {
                this.socket = s;
                this.out = os;
                this.remoteShellId = rId;
                this.useFastInjector = false;
            }
            status = Status.CONNECTED;
            Log.i(TAG, "Connected to local ADB shell on " + HOST + ":" + PORT);

            startReaderThread(s, in);

            try {
                String apkPath = context.getPackageCodePath();
                String startInjector = "CLASSPATH=" + apkPath + " app_process / "
                    + AdbKeyInjector.class.getName() + "\n";
                synchronized (writeLock) {
                    if (out != null && remoteShellId != 0) {
                        sendPacket(out, A_WRTE, localShellId, remoteShellId, startInjector.getBytes(StandardCharsets.UTF_8));
                    }
                }
            } catch (Exception e) {
                Log.w(TAG, "Could not start fast key injector, using input keyevent fallback", e);
            }
            return true;
        } catch (Exception e) {
            Log.w(TAG, "Local ADB connection failed: " + e.getMessage());
            lastError = e.getMessage() != null ? e.getMessage() : e.toString();
            status = Status.DISCONNECTED;
            closeQuietly();
            return false;
        }
    }

    private void startReaderThread(Socket s, DataInputStream in) {
        Thread t = new Thread(() -> {
            try {
                while (!s.isClosed()) {
                    AdbPacket pkt = readPacket(in);
                    if (pkt.command == A_WRTE) {
                        if (pkt.data != null && pkt.data.length > 0) {
                            String text = new String(pkt.data, StandardCharsets.UTF_8);
                            if (text.contains("READY")) {
                                useFastInjector = true;
                                Log.i(TAG, "Fast in-memory AdbKeyInjector active");
                            } else if (text.contains("Exception") || text.contains("Error")) {
                                Log.w(TAG, "ADB shell output: " + text.trim());
                            }
                        }
                        synchronized (writeLock) {
                            if (out != null && pkt.arg0 != 0) {
                                sendPacket(out, A_OKAY, localShellId, pkt.arg0, new byte[0]);
                            }
                        }
                    } else if (pkt.command == A_CLSE) {
                        break;
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (socket == s) {
                    closeQuietly();
                    status = Status.DISCONNECTED;
                }
            }
        }, "LocalAdbReader");
        t.setDaemon(true);
        t.start();
    }

    private void closeQuietly() {
        useFastInjector = false;
        synchronized (writeLock) {
            remoteShellId = 0;
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
                socket = null;
            }
            out = null;
        }
    }

    private static void sendPacket(OutputStream os, int command, int arg0, int arg1, byte[] data) throws IOException {
        byte[] payload = data != null ? data : new byte[0];
        int crc = 0;
        for (byte b : payload) {
            crc += (b & 0xFF);
        }
        ByteBuffer buf = ByteBuffer.allocate(24 + payload.length).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(command);
        buf.putInt(arg0);
        buf.putInt(arg1);
        buf.putInt(payload.length);
        buf.putInt(crc);
        buf.putInt(command ^ 0xFFFFFFFF);
        buf.put(payload);
        os.write(buf.array());
        os.flush();
    }

    private static AdbPacket readPacket(DataInputStream in) throws IOException {
        byte[] hdr = new byte[24];
        in.readFully(hdr);
        ByteBuffer buf = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN);
        int command = buf.getInt();
        int arg0 = buf.getInt();
        int arg1 = buf.getInt();
        int len = buf.getInt();
        buf.getInt(); // crc
        buf.getInt(); // magic
        byte[] data = new byte[Math.max(0, len)];
        if (len > 0) {
            in.readFully(data);
        }
        return new AdbPacket(command, arg0, arg1, data);
    }

    private static class AdbPacket {
        final int command;
        final int arg0;
        final int arg1;
        final byte[] data;

        AdbPacket(int command, int arg0, int arg1, byte[] data) {
            this.command = command;
            this.arg0 = arg0;
            this.arg1 = arg1;
            this.data = data;
        }
    }

    private void ensureKeyPair() {
        File privFile = new File(context.getFilesDir(), "adbkey.pk8");
        File pubFile = new File(context.getFilesDir(), "adbkey.x509");
        try {
            if (privFile.exists() && pubFile.exists()) {
                byte[] privBytes = readAll(privFile);
                byte[] pubBytes = readAll(pubFile);
                KeyFactory kf = KeyFactory.getInstance("RSA");
                keyPair = new KeyPair(
                    kf.generatePublic(new X509EncodedKeySpec(pubBytes)),
                    kf.generatePrivate(new PKCS8EncodedKeySpec(privBytes))
                );
                return;
            }
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            keyPair = gen.generateKeyPair();
            writeAll(privFile, keyPair.getPrivate().getEncoded());
            writeAll(pubFile, keyPair.getPublic().getEncoded());
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize ADB keypair", e);
        }
    }

    private static byte[] readAll(File f) throws IOException {
        byte[] data = new byte[(int) f.length()];
        try (FileInputStream fis = new FileInputStream(f)) {
            int offset = 0;
            while (offset < data.length) {
                int r = fis.read(data, offset, data.length - offset);
                if (r < 0) break;
                offset += r;
            }
        }
        return data;
    }

    private static void writeAll(File f, byte[] data) throws IOException {
        try (FileOutputStream fos = new FileOutputStream(f)) {
            fos.write(data);
        }
    }

    private static byte[] signToken(byte[] token, PrivateKey privateKey) throws Exception {
        byte[] input = new byte[SHA1_DIGEST_INFO_PREFIX.length + token.length];
        System.arraycopy(SHA1_DIGEST_INFO_PREFIX, 0, input, 0, SHA1_DIGEST_INFO_PREFIX.length);
        System.arraycopy(token, 0, input, SHA1_DIGEST_INFO_PREFIX.length, token.length);
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, privateKey);
        return cipher.doFinal(input);
    }

    private static byte[] encodeAdbPublicKey(RSAPublicKey key) {
        BigInteger n = key.getModulus();
        BigInteger r32 = BigInteger.ONE.shiftLeft(32);
        BigInteger n0inv = r32.subtract(n.modInverse(r32));
        BigInteger rr = BigInteger.ONE.shiftLeft(2048).pow(2).mod(n);

        ByteBuffer buf = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN);
        buf.putInt(64);
        buf.putInt(n0inv.intValue());

        byte[] nBytes = toUnsignedLittleEndian(n, 256);
        byte[] rrBytes = toUnsignedLittleEndian(rr, 256);
        buf.put(nBytes);
        buf.put(rrBytes);
        buf.putInt(key.getPublicExponent().intValue());

        String b64 = Base64.encodeToString(buf.array(), Base64.NO_WRAP);
        return (b64 + " androidtv-homekit\0").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] toUnsignedLittleEndian(BigInteger val, int length) {
        byte[] be = val.toByteArray();
        byte[] out = new byte[length];
        int srcPos = Math.max(0, be.length - length);
        int copyLen = Math.min(be.length, length);
        for (int i = 0; i < copyLen; i++) {
            out[i] = be[be.length - 1 - i];
        }
        if (srcPos > 0 && be[0] == 0 && copyLen < length) {
            Arrays.fill(out, copyLen, length, (byte) 0);
        }
        return out;
    }
}
