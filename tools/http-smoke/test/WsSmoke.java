package link.sharedworld.realtime;

import link.sharedworld.api.TestTls;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Smoke test for SimpleWebSocketConnector against a hand-written RFC 6455 server. */
public final class WsSmoke {
    private static int failures;
    private static int passes;

    static void check(String name, boolean ok, String detail) {
        if (ok) {
            passes++;
        } else {
            failures++;
        }
        System.out.println((ok ? "PASS " : "FAIL ") + name + (detail == null || detail.isEmpty() ? "" : "  [" + detail + "]"));
    }

    // ---- server ----
    static final Map<String, String> lastRequestHeaders = new HashMap<String, String>();
    static volatile int serverSawCloseCode = -1;
    static volatile boolean serverSawEofAfterClose;
    static volatile boolean allClientFramesMasked = true;
    static volatile int serverReceivedMaxFragments;
    static final AtomicInteger serverConnections = new AtomicInteger();

    static final class Frame {
        int opcode;
        boolean fin;
        byte[] payload;
    }

    static Frame readFrame(InputStream in) throws IOException {
        int b0 = in.read();
        if (b0 < 0) {
            return null;
        }
        int b1 = in.read();
        Frame f = new Frame();
        f.fin = (b0 & 0x80) != 0;
        f.opcode = b0 & 0xF;
        if ((b1 & 0x80) == 0) {
            allClientFramesMasked = false;
        }
        long len = b1 & 0x7F;
        if (len == 126) {
            len = (in.read() << 8) | in.read();
        } else if (len == 127) {
            len = 0;
            for (int i = 0; i < 8; i++) {
                len = (len << 8) | in.read();
            }
        }
        byte[] mask = new byte[4];
        if ((b1 & 0x80) != 0) {
            readFully(in, mask);
        }
        f.payload = new byte[(int) len];
        readFully(in, f.payload);
        for (int i = 0; i < f.payload.length; i++) {
            f.payload[i] ^= mask[i & 3];
        }
        return f;
    }

    static void readFully(InputStream in, byte[] b) throws IOException {
        int o = 0;
        while (o < b.length) {
            int n = in.read(b, o, b.length - o);
            if (n < 0) {
                throw new IOException("eof");
            }
            o += n;
        }
    }

    static synchronized void send(OutputStream out, int opcode, boolean fin, byte[] payload) throws IOException {
        ByteArrayOutputStream f = new ByteArrayOutputStream();
        f.write((fin ? 0x80 : 0) | opcode);
        if (payload.length < 126) {
            f.write(payload.length);
        } else if (payload.length <= 0xFFFF) {
            f.write(126);
            f.write(payload.length >> 8);
            f.write(payload.length);
        } else {
            f.write(127);
            for (int s = 56; s >= 0; s -= 8) {
                f.write((int) (((long) payload.length) >> s));
            }
        }
        f.write(payload, 0, payload.length);
        out.write(f.toByteArray());
        out.flush();
    }

    static void handle(final Socket s) {
        serverConnections.incrementAndGet();
        try {
            InputStream in = new BufferedInputStream(s.getInputStream());
            OutputStream out = s.getOutputStream();
            StringBuilder head = new StringBuilder();
            while (!head.toString().endsWith("\r\n\r\n")) {
                int c = in.read();
                if (c < 0) {
                    return;
                }
                head.append((char) c);
            }
            String[] lines = head.toString().split("\r\n");
            String path = lines[0].split(" ")[1];
            Map<String, String> h = new HashMap<String, String>();
            for (int i = 1; i < lines.length; i++) {
                int idx = lines[i].indexOf(':');
                if (idx > 0) {
                    h.put(lines[i].substring(0, idx).trim().toLowerCase(Locale.ROOT), lines[i].substring(idx + 1).trim());
                }
            }
            synchronized (lastRequestHeaders) {
                lastRequestHeaders.clear();
                lastRequestHeaders.putAll(h);
                lastRequestHeaders.put(":request-line", lines[0]);
            }
            if (path.startsWith("/reject")) {
                out.write("HTTP/1.1 401 Unauthorized\r\nContent-Length: 0\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
                out.flush();
                return;
            }
            if (path.startsWith("/silent")) {
                Thread.sleep(8000);
                return;
            }
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            String accept = Base64.getEncoder().encodeToString(sha1.digest(
                    (h.get("sec-websocket-key") + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.ISO_8859_1)));
            if (path.startsWith("/badaccept")) {
                accept = "AAAAAAAAAAAAAAAAAAAAAAAAAAA=";
            }
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "
                    + accept + "\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
            out.flush();

            ByteArrayOutputStream assembled = new ByteArrayOutputStream();
            int fragments = 0;
            while (true) {
                Frame f = readFrame(in);
                if (f == null) {
                    serverSawEofAfterClose = serverSawCloseCode >= 0;
                    return;
                }
                if (f.opcode == 0x8) {
                    serverSawCloseCode = f.payload.length >= 2 ? ((f.payload[0] & 0xFF) << 8) | (f.payload[1] & 0xFF) : 1005;
                    if (path.startsWith("/echo-close-ack")) {
                        send(out, 0x8, true, f.payload);
                    }
                    // wait for EOF to confirm the client then closed the TCP connection
                    serverSawEofAfterClose = in.read() < 0;
                    return;
                }
                if (f.opcode == 0xA) {
                    assembled.reset();
                    assembled.write(f.payload, 0, f.payload.length);
                    pongPayload = new String(f.payload, StandardCharsets.UTF_8);
                    pongLatch.countDown();
                    continue;
                }
                if (f.opcode == 0x9) {
                    send(out, 0xA, true, f.payload);
                    continue;
                }
                // text/continuation
                if (f.opcode == 0x1) {
                    assembled.reset();
                    fragments = 0;
                }
                assembled.write(f.payload, 0, f.payload.length);
                fragments++;
                if (!f.fin) {
                    continue;
                }
                serverReceivedMaxFragments = Math.max(serverReceivedMaxFragments, fragments);
                String text = new String(assembled.toByteArray(), StandardCharsets.UTF_8);
                assembled.reset();
                if (text.equals("frag")) {
                    byte[] o = "ö".getBytes(StandardCharsets.UTF_8); // C3 B6, split across frames
                    send(out, 0x1, false, concat("Hel".getBytes(StandardCharsets.UTF_8), new byte[]{o[0]}));
                    send(out, 0x9, true, "mid".getBytes(StandardCharsets.UTF_8)); // control frame inside a fragmented message
                    send(out, 0x0, false, concat(new byte[]{o[1]}, "lo ".getBytes(StandardCharsets.UTF_8)));
                    send(out, 0x0, true, "w€rld".getBytes(StandardCharsets.UTF_8));
                } else if (text.equals("ping")) {
                    send(out, 0x9, true, "pp".getBytes(StandardCharsets.UTF_8));
                } else if (text.equals("big")) {
                    send(out, 0x1, true, repeat('a', 300));
                    send(out, 0x1, true, repeat('b', 70_000));
                } else if (text.equals("binary")) {
                    send(out, 0x2, true, new byte[]{1, 2, 3});
                    send(out, 0x1, true, "after-binary".getBytes(StandardCharsets.UTF_8));
                } else if (text.equals("close")) {
                    send(out, 0x8, true, new byte[]{0x03, (byte) 0xE9}); // 1001 going away
                    // expect the client to echo a Close, then to hang up
                    Frame reply = readFrame(in);
                    closeEchoCode = reply != null && reply.opcode == 0x8 && reply.payload.length >= 2
                            ? ((reply.payload[0] & 0xFF) << 8) | (reply.payload[1] & 0xFF) : -1;
                    closeEchoEof = in.read() < 0;
                    closeLatch.countDown();
                    return;
                } else if (text.equals("drop")) {
                    s.close();
                    return;
                } else {
                    send(out, 0x1, true, ("echo:" + text).getBytes(StandardCharsets.UTF_8));
                }
            }
        } catch (Exception ignored) {
            // connection ended
        } finally {
            try {
                s.close();
            } catch (IOException ignored) {
                // n/a
            }
        }
    }

    static volatile String pongPayload;
    static volatile java.util.concurrent.CountDownLatch pongLatch = new java.util.concurrent.CountDownLatch(1);
    static volatile int closeEchoCode = -2;
    static volatile boolean closeEchoEof;
    static volatile java.util.concurrent.CountDownLatch closeLatch = new java.util.concurrent.CountDownLatch(1);

    static byte[] concat(byte[] a, byte[] b) {
        byte[] r = new byte[a.length + b.length];
        System.arraycopy(a, 0, r, 0, a.length);
        System.arraycopy(b, 0, r, a.length, b.length);
        return r;
    }

    static byte[] repeat(char c, int n) {
        byte[] r = new byte[n];
        java.util.Arrays.fill(r, (byte) c);
        return r;
    }

    static ServerSocket startServer(SSLContext tls) throws IOException {
        final ServerSocket server = tls == null
                ? new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
                : ((SSLServerSocketFactory) tls.getServerSocketFactory()).createServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        Thread acceptor = new Thread(new Runnable() {
            public void run() {
                while (!server.isClosed()) {
                    try {
                        final Socket s = server.accept();
                        Thread t = new Thread(new Runnable() {
                            public void run() {
                                handle(s);
                            }
                        }, "ws-server-conn");
                        t.setDaemon(true);
                        t.start();
                    } catch (IOException e) {
                        return;
                    }
                }
            }
        }, "ws-acceptor");
        acceptor.setDaemon(true);
        acceptor.start();
        return server;
    }

    // ---- client side ----
    static final class Events implements SharedWorldPushChannel.TransportEvents {
        final BlockingQueue<String> messages = new LinkedBlockingQueue<String>();
        final AtomicInteger disconnects = new AtomicInteger();
        final java.util.concurrent.CountDownLatch disconnected = new java.util.concurrent.CountDownLatch(1);

        public void onMessage(String text) {
            messages.add(text);
        }

        public void onDisconnect() {
            disconnects.incrementAndGet();
            disconnected.countDown();
        }

        String next() throws InterruptedException {
            return messages.poll(5, TimeUnit.SECONDS);
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("java.version=" + System.getProperty("java.version"));
        ServerSocket server = startServer(null);
        int port = server.getLocalPort();
        plainTests(port, new SimpleWebSocketConnector());

        SSLContext tls = TestTls.selfSignedLocalhostContext();
        if (tls == null) {
            System.out.println("SKIP wss tests (no keytool)");
        } else {
            ServerSocket secure = startServer(tls);
            System.out.println("-- wss (TLS, hostname verification on)");
            SimpleWebSocketConnector connector = new SimpleWebSocketConnector(tls.getSocketFactory(), 15_000);
            Events events = new Events();
            SharedWorldPushChannel.Transport t = connector.connect(URI.create("wss://localhost:" + secure.getLocalPort() + "/echo"), "tok", events);
            t.sendText("secure-hello");
            check("wss text echo", "echo:secure-hello".equals(events.next()), "");
            t.close();
            check("wss close -> onDisconnect", events.disconnected.await(3, TimeUnit.SECONDS), "");
            // wrong host name must fail certificate hostname verification (cert is for localhost / 127.0.0.1 SAN)
            try {
                connector.connect(URI.create("wss://127.0.0.2:" + secure.getLocalPort() + "/echo"), "tok", new Events());
                check("wss hostname verification rejects mismatched host", false, "connected");
            } catch (Exception expected) {
                check("wss hostname verification rejects mismatched host", true, expected.getClass().getSimpleName());
            }
            try {
                new SimpleWebSocketConnector().connect(URI.create("wss://localhost:" + secure.getLocalPort() + "/echo"), "tok", new Events());
                check("wss untrusted (self-signed) cert rejected by default trust store", false, "connected");
            } catch (Exception expected) {
                check("wss untrusted (self-signed) cert rejected by default trust store", true, expected.getClass().getSimpleName());
            }
        }
        System.out.println("RESULT passes=" + passes + " failures=" + failures);
        System.exit(failures == 0 ? 0 : 1);
    }

    static void plainTests(int port, SimpleWebSocketConnector connector) throws Exception {
        System.out.println("-- ws:// tests");
        Events events = new Events();
        SharedWorldPushChannel.Transport t = connector.connect(URI.create("ws://127.0.0.1:" + port + "/echo?x=1&y=2"), "secret-token", events);
        String requestLine;
        Map<String, String> hdr;
        synchronized (lastRequestHeaders) {
            hdr = new HashMap<String, String>(lastRequestHeaders);
        }
        requestLine = hdr.get(":request-line");
        check("handshake: request line keeps path+query", "GET /echo?x=1&y=2 HTTP/1.1".equals(requestLine), requestLine);
        check("handshake: authorization: Bearer header sent", "Bearer secret-token".equals(hdr.get("authorization")), hdr.get("authorization"));
        check("handshake: Upgrade/Connection/Version/Key headers", "websocket".equalsIgnoreCase(hdr.get("upgrade"))
                && hdr.get("connection").toLowerCase(Locale.ROOT).contains("upgrade") && "13".equals(hdr.get("sec-websocket-version"))
                && hdr.get("sec-websocket-key") != null && Base64.getDecoder().decode(hdr.get("sec-websocket-key")).length == 16, hdr.toString());
        check("handshake: Host header", ("127.0.0.1:" + port).equals(hdr.get("host")), hdr.get("host"));

        t.sendText("hello é€");
        check("text echo (masked client frame, UTF-8)", "echo:hello é€".equals(events.next()), "");
        StringBuilder big = new StringBuilder();
        for (int i = 0; i < 70_000; i++) {
            big.append((char) ('a' + i % 26));
        }
        t.sendText(big.toString());
        String echoed = events.next();
        check("client sends 70000-byte frame (64-bit length path)", echoed != null && echoed.equals("echo:" + big), echoed == null ? "null" : "len=" + echoed.length());
        check("all client frames were masked", allClientFramesMasked, "");

        t.sendText("frag");
        String frag = events.next();
        check("server fragmentation (text+cont+cont, multibyte char split, ping in between) reassembled", "Helölo w€rld".equals(frag), frag);
        t.sendText("big");
        String m1 = events.next();
        String m2 = events.next();
        check("16-bit and 64-bit server frame lengths", m1 != null && m1.length() == 300 && m2 != null && m2.length() == 70_000, (m1 == null ? -1 : m1.length()) + "," + (m2 == null ? -1 : m2.length()));
        t.sendText("binary");
        check("binary frame ignored, next text delivered", "after-binary".equals(events.next()), "");

        pongLatch = new java.util.concurrent.CountDownLatch(1);
        pongPayload = null;
        t.sendText("ping");
        boolean ponged = pongLatch.await(5, TimeUnit.SECONDS);
        // server answers the client's pong implicitly by receiving it; the "mid" ping from the frag test was also answered
        check("ping answered with pong carrying the same payload", ponged && "pp".equals(pongPayload), String.valueOf(pongPayload));

        // thread safety: many concurrent senders
        final SharedWorldPushChannel.Transport tt = t;
        Thread[] senders = new Thread[8];
        for (int i = 0; i < senders.length; i++) {
            final int id = i;
            senders[i] = new Thread(new Runnable() {
                public void run() {
                    for (int k = 0; k < 50; k++) {
                        tt.sendText("c" + id + "-" + k);
                    }
                }
            });
            senders[i].start();
        }
        for (Thread s : senders) {
            s.join();
        }
        int received = 0;
        java.util.Set<String> seen = new java.util.HashSet<String>();
        String m;
        while (received < 400 && (m = events.next()) != null) {
            received++;
            seen.add(m);
        }
        check("8 concurrent senders x 50 messages: all 400 echoed intact", received == 400 && seen.size() == 400, received + "/" + seen.size());

        // local close: Close frame 1000 then TCP close, onDisconnect exactly once
        serverSawCloseCode = -1;
        t.close();
        t.close();
        check("local close -> onDisconnect", events.disconnected.await(3, TimeUnit.SECONDS), "");
        Thread.sleep(400);
        check("local close: server saw Close(1000) and then EOF", serverSawCloseCode == 1000 && serverSawEofAfterClose, "code=" + serverSawCloseCode + " eof=" + serverSawEofAfterClose);
        check("onDisconnect fired exactly once (double close)", events.disconnects.get() == 1, "count=" + events.disconnects.get());
        t.sendText("after-close"); // must not throw

        // server-initiated close
        events = new Events();
        closeLatch = new java.util.concurrent.CountDownLatch(1);
        t = connector.connect(URI.create("ws://127.0.0.1:" + port + "/echo"), "tok", events);
        t.sendText("close");
        check("server Close -> client echoes Close(1001) and hangs up", closeLatch.await(5, TimeUnit.SECONDS) && closeEchoCode == 1001 && closeEchoEof, "echoCode=" + closeEchoCode + " eof=" + closeEchoEof);
        check("server Close -> onDisconnect", events.disconnected.await(3, TimeUnit.SECONDS), "");
        Thread.sleep(300);
        check("server close: onDisconnect exactly once", events.disconnects.get() == 1, "count=" + events.disconnects.get());

        // abrupt drop
        events = new Events();
        t = connector.connect(URI.create("ws://127.0.0.1:" + port + "/echo"), "tok", events);
        t.sendText("drop");
        check("abrupt TCP drop -> onDisconnect", events.disconnected.await(5, TimeUnit.SECONDS), "");
        Thread.sleep(300);
        check("abrupt drop: onDisconnect exactly once", events.disconnects.get() == 1, "count=" + events.disconnects.get());
        t.close();
        Thread.sleep(200);
        check("close after drop does not double-fire", events.disconnects.get() == 1, "count=" + events.disconnects.get());

        // handshake failures
        try {
            connector.connect(URI.create("ws://127.0.0.1:" + port + "/badaccept"), "tok", new Events());
            check("bad Sec-WebSocket-Accept rejected", false, "connected");
        } catch (java.io.IOException expected) {
            check("bad Sec-WebSocket-Accept rejected", expected.getMessage().contains("Accept"), expected.getMessage());
        }
        try {
            connector.connect(URI.create("ws://127.0.0.1:" + port + "/reject"), "tok", new Events());
            check("non-101 response rejected", false, "connected");
        } catch (java.io.IOException expected) {
            check("non-101 response rejected", expected.getMessage().contains("401"), expected.getMessage());
        }
        long t0 = System.nanoTime();
        try {
            new SimpleWebSocketConnector(null, 1000).connect(URI.create("ws://127.0.0.1:" + port + "/silent"), "tok", new Events());
            check("handshake timeout", false, "connected");
        } catch (SocketTimeoutException expected) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check("handshake read timeout -> SocketTimeoutException (configured 1s; production 15s)", ms >= 900 && ms < 4000, ms + " ms");
        }
        try {
            new SimpleWebSocketConnector(null, 1000).connect(URI.create("ws://127.0.0.1:1/echo"), "tok", new Events());
            check("connection refused", false, "connected");
        } catch (java.net.ConnectException expected) {
            check("connection refused -> ConnectException", true, "");
        }
    }
}
