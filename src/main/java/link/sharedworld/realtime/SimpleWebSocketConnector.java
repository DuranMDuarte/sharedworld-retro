package link.sharedworld.realtime;

import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Production transport for the realtime channel on Java 8, where no JDK
 * WebSocket client exists: a minimal self-contained RFC 6455 client.
 *
 * <p>Supports ws:// and wss:// (TLS 1.2, plus 1.3 when the JVM has it, with
 * hostname verification), the HTTP upgrade handshake with
 * {@code Sec-WebSocket-Accept} validation, an extra
 * {@code authorization: Bearer ...} header, masked client text frames,
 * fragmented text messages, ping/pong, and the close handshake. No
 * extensions or subprotocols are negotiated (so RSV bits must be zero).
 * One daemon reader thread per connection delivers whole messages to
 * {@link SharedWorldPushChannel.TransportEvents#onMessage}; outbound text is
 * written by a per-connection daemon writer thread so
 * {@link SharedWorldPushChannel.Transport#sendText} never blocks the caller.
 * {@code onDisconnect} fires exactly once per connection, whoever ends it.</p>
 */
public final class SimpleWebSocketConnector implements SharedWorldPushChannel.TransportConnector {
    private static final long CONNECT_TIMEOUT_MS = 15_000L;
    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final int MAX_MESSAGE_BYTES = 16 * 1024 * 1024;
    private static final int MAX_HANDSHAKE_BYTES = 16 * 1024;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SSLSocketFactory sslSocketFactory;
    private final long connectTimeoutMs;

    public SimpleWebSocketConnector() {
        this(null, CONNECT_TIMEOUT_MS);
    }

    /** Overrides exist for tests (self-signed certificates, short timeouts); pass null for the JVM default TLS. */
    public SimpleWebSocketConnector(SSLSocketFactory sslSocketFactory, long connectTimeoutMs) {
        this.sslSocketFactory = sslSocketFactory;
        this.connectTimeoutMs = connectTimeoutMs;
    }

    @Override
    public SharedWorldPushChannel.Transport connect(
            URI uri,
            String bearerToken,
            SharedWorldPushChannel.TransportEvents events
    ) throws Exception {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        boolean secure;
        if ("wss".equals(scheme) || "https".equals(scheme)) {
            secure = true;
        } else if ("ws".equals(scheme) || "http".equals(scheme)) {
            secure = false;
        } else {
            throw new IOException("Unsupported WebSocket scheme: " + uri.getScheme());
        }
        String host = uri.getHost();
        if (host == null) {
            throw new IOException("WebSocket URI has no host: " + uri);
        }
        int port = uri.getPort() >= 0 ? uri.getPort() : (secure ? 443 : 80);
        if (bearerToken != null && (bearerToken.indexOf('\r') >= 0 || bearerToken.indexOf('\n') >= 0)) {
            throw new IOException("Invalid bearer token.");
        }
        String socketHost = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        String path = uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath();
        if (uri.getRawQuery() != null) {
            path += "?" + uri.getRawQuery();
        }
        boolean defaultPort = port == (secure ? 443 : 80);
        String hostHeader = host + (defaultPort ? "" : ":" + port);

        Socket socket = new Socket();
        boolean success = false;
        try {
            socket.setTcpNoDelay(true);
            socket.setKeepAlive(true);
            socket.connect(new InetSocketAddress(socketHost, port), (int) this.connectTimeoutMs);
            socket.setSoTimeout((int) this.connectTimeoutMs);
            if (secure) {
                SSLSocketFactory factory = this.sslSocketFactory != null
                        ? this.sslSocketFactory
                        : (SSLSocketFactory) SSLSocketFactory.getDefault();
                SSLSocket tls = (SSLSocket) factory.createSocket(socket, socketHost, port, true);
                socket = tls;
                SSLParameters parameters = tls.getSSLParameters();
                List<String> supported = Arrays.asList(tls.getSupportedProtocols());
                List<String> protocols = new ArrayList<String>();
                if (supported.contains("TLSv1.3")) {
                    protocols.add("TLSv1.3");
                }
                if (supported.contains("TLSv1.2")) {
                    protocols.add("TLSv1.2");
                }
                if (!protocols.isEmpty()) {
                    parameters.setProtocols(protocols.toArray(new String[0]));
                }
                parameters.setEndpointIdentificationAlgorithm("HTTPS");
                tls.setSSLParameters(parameters);
                tls.startHandshake();
            }

            byte[] keyBytes = new byte[16];
            RANDOM.nextBytes(keyBytes);
            String key = Base64.getEncoder().encodeToString(keyBytes);
            StringBuilder request = new StringBuilder();
            request.append("GET ").append(path).append(" HTTP/1.1\r\n");
            request.append("Host: ").append(hostHeader).append("\r\n");
            request.append("Upgrade: websocket\r\n");
            request.append("Connection: Upgrade\r\n");
            request.append("Sec-WebSocket-Key: ").append(key).append("\r\n");
            request.append("Sec-WebSocket-Version: 13\r\n");
            if (bearerToken != null) {
                request.append("authorization: Bearer ").append(bearerToken).append("\r\n");
            }
            request.append("\r\n");
            OutputStream out = socket.getOutputStream();
            out.write(request.toString().getBytes(StandardCharsets.ISO_8859_1));
            out.flush();

            BufferedInputStream in = new BufferedInputStream(socket.getInputStream(), 16 * 1024);
            validateHandshake(readHandshakeResponse(in), key);

            socket.setSoTimeout(0);
            Connection connection = new Connection(socket, in, out, events);
            connection.start();
            success = true;
            return connection;
        } finally {
            if (!success) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // Nothing more to release.
                }
            }
        }
    }

    private static String readHandshakeResponse(InputStream in) throws IOException {
        ByteArrayOutputStream head = new ByteArrayOutputStream();
        int state = 0; // matches \r\n\r\n
        while (state < 4) {
            int value = in.read();
            if (value < 0) {
                throw new IOException("WebSocket handshake failed: connection closed.");
            }
            head.write(value);
            if (head.size() > MAX_HANDSHAKE_BYTES) {
                throw new IOException("WebSocket handshake response too large.");
            }
            if ((state == 0 || state == 2) && value == '\r') {
                state++;
            } else if ((state == 1 || state == 3) && value == '\n') {
                state++;
            } else {
                state = value == '\r' ? 1 : 0;
            }
        }
        return new String(head.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    private static void validateHandshake(String response, String key) throws IOException {
        String[] lines = response.split("\r\n");
        String status = lines.length > 0 ? lines[0] : "";
        String[] parts = status.split(" ", 3);
        if (parts.length < 2 || !parts[0].startsWith("HTTP/1.") || !"101".equals(parts[1])) {
            throw new IOException("WebSocket handshake rejected: " + status);
        }
        Map<String, String> headers = new HashMap<String, String>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon > 0) {
                String name = lines[i].substring(0, colon).trim().toLowerCase(Locale.ROOT);
                String value = lines[i].substring(colon + 1).trim();
                String previous = headers.get(name);
                headers.put(name, previous == null ? value : previous + ", " + value);
            }
        }
        if (!"websocket".equalsIgnoreCase(headers.get("upgrade"))) {
            throw new IOException("WebSocket handshake failed: missing Upgrade: websocket.");
        }
        String connection = headers.get("connection");
        if (connection == null || !connection.toLowerCase(Locale.ROOT).contains("upgrade")) {
            throw new IOException("WebSocket handshake failed: missing Connection: Upgrade.");
        }
        if (headers.get("sec-websocket-extensions") != null && !headers.get("sec-websocket-extensions").isEmpty()) {
            throw new IOException("WebSocket handshake failed: unrequested extension negotiated.");
        }
        String accept = headers.get("sec-websocket-accept");
        if (!expectedAccept(key).equals(accept)) {
            throw new IOException("WebSocket handshake failed: bad Sec-WebSocket-Accept.");
        }
    }

    /** Visible for tests and for the echo server in the smoke harness. */
    public static String expectedAccept(String key) {
        try {
            MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
            return Base64.getEncoder().encodeToString(sha1.digest((key + GUID).getBytes(StandardCharsets.ISO_8859_1)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static final class ProtocolException extends IOException {
        final int closeCode;

        ProtocolException(int closeCode, String message) {
            super(message);
            this.closeCode = closeCode;
        }
    }

    private static final class Connection implements SharedWorldPushChannel.Transport {
        private static final int OP_CONT = 0x0;
        private static final int OP_TEXT = 0x1;
        private static final int OP_BINARY = 0x2;
        private static final int OP_CLOSE = 0x8;
        private static final int OP_PING = 0x9;
        private static final int OP_PONG = 0xA;

        private final Socket socket;
        private final InputStream in;
        private final OutputStream out;
        private final SharedWorldPushChannel.TransportEvents events;
        private final ReentrantLock writeLock = new ReentrantLock();
        private final AtomicBoolean finished = new AtomicBoolean(false);
        private volatile boolean closeSent;
        private final ExecutorService writer = Executors.newSingleThreadExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "sharedworld-websocket-writer");
                thread.setDaemon(true);
                return thread;
            }
        });

        Connection(Socket socket, InputStream in, OutputStream out, SharedWorldPushChannel.TransportEvents events) {
            this.socket = socket;
            this.in = in;
            this.out = out;
            this.events = events;
        }

        void start() {
            Thread reader = new Thread(new Runnable() {
                @Override
                public void run() {
                    readLoop();
                }
            }, "sharedworld-websocket-reader");
            reader.setDaemon(true);
            reader.start();
        }

        @Override
        public void sendText(final String text) {
            if (this.finished.get()) {
                return;
            }
            try {
                this.writer.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            writeFrame(OP_TEXT, text.getBytes(StandardCharsets.UTF_8), true);
                        } catch (IOException failure) {
                            finish();
                        }
                    }
                });
            } catch (RejectedExecutionException closed) {
                // Already finished.
            }
        }

        @Override
        public void close() {
            sendCloseFrame(1000, "bye");
            finish();
        }

        private void finish() {
            if (!this.finished.compareAndSet(false, true)) {
                return;
            }
            try {
                this.socket.close();
            } catch (IOException ignored) {
                // Closing is the goal.
            }
            this.writer.shutdownNow();
            try {
                this.events.onDisconnect();
            } catch (RuntimeException ignored) {
                // A throwing listener must not kill the reader thread's cleanup.
            }
        }

        /** Best effort: skipped if another write holds the socket (a stalled peer) for more than a moment. */
        private void sendCloseFrame(int code, String reason) {
            if (this.closeSent) {
                return;
            }
            this.closeSent = true;
            byte[] reasonBytes = reason == null ? new byte[0] : reason.getBytes(StandardCharsets.UTF_8);
            byte[] payload = new byte[2 + reasonBytes.length];
            payload[0] = (byte) (code >> 8);
            payload[1] = (byte) code;
            System.arraycopy(reasonBytes, 0, payload, 2, reasonBytes.length);
            try {
                writeFrameWithin(OP_CLOSE, payload, 200L);
            } catch (IOException ignored) {
                // The socket is going away anyway.
            }
        }

        private void writeFrame(int opcode, byte[] payload, boolean fin) throws IOException {
            this.writeLock.lock();
            try {
                writeFrameLocked(opcode, payload, fin);
            } finally {
                this.writeLock.unlock();
            }
        }

        private void writeFrameWithin(int opcode, byte[] payload, long waitMs) throws IOException {
            try {
                if (!this.writeLock.tryLock(waitMs, TimeUnit.MILLISECONDS)) {
                    return;
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return;
            }
            try {
                writeFrameLocked(opcode, payload, true);
            } finally {
                this.writeLock.unlock();
            }
        }

        private void writeFrameLocked(int opcode, byte[] payload, boolean fin) throws IOException {
            int length = payload.length;
            ByteArrayOutputStream frame = new ByteArrayOutputStream(length + 14);
            frame.write((fin ? 0x80 : 0x00) | opcode);
            if (length < 126) {
                frame.write(0x80 | length);
            } else if (length <= 0xFFFF) {
                frame.write(0x80 | 126);
                frame.write(length >> 8);
                frame.write(length);
            } else {
                frame.write(0x80 | 127);
                long wide = length;
                for (int shift = 56; shift >= 0; shift -= 8) {
                    frame.write((int) (wide >> shift));
                }
            }
            byte[] mask = new byte[4];
            RANDOM.nextBytes(mask);
            frame.write(mask, 0, 4);
            byte[] masked = new byte[length];
            for (int i = 0; i < length; i++) {
                masked[i] = (byte) (payload[i] ^ mask[i & 3]);
            }
            frame.write(masked, 0, length);
            this.out.write(frame.toByteArray());
            this.out.flush();
        }

        private void readLoop() {
            ByteArrayOutputStream message = new ByteArrayOutputStream();
            boolean assembling = false;
            boolean assemblingText = false;
            try {
                while (!this.finished.get()) {
                    int first = readByte();
                    int second = readByte();
                    boolean fin = (first & 0x80) != 0;
                    if ((first & 0x70) != 0) {
                        throw new ProtocolException(1002, "RSV bits set without negotiated extension.");
                    }
                    int opcode = first & 0x0F;
                    if ((second & 0x80) != 0) {
                        throw new ProtocolException(1002, "Server frame was masked.");
                    }
                    long length = second & 0x7F;
                    if (length == 126) {
                        length = (readByte() << 8) | readByte();
                    } else if (length == 127) {
                        length = 0;
                        for (int i = 0; i < 8; i++) {
                            length = (length << 8) | readByte();
                        }
                        if (length < 0) {
                            throw new ProtocolException(1002, "Invalid frame length.");
                        }
                    }
                    boolean control = (opcode & 0x8) != 0;
                    if (control && (length > 125 || !fin)) {
                        throw new ProtocolException(1002, "Invalid control frame.");
                    }
                    if (length > MAX_MESSAGE_BYTES || (!control && message.size() + length > MAX_MESSAGE_BYTES)) {
                        throw new ProtocolException(1009, "Message too large.");
                    }
                    byte[] payload = readFully((int) length);

                    switch (opcode) {
                        case OP_PING:
                            writeFrame(OP_PONG, payload, true);
                            break;
                        case OP_PONG:
                            break;
                        case OP_CLOSE:
                            int code = payload.length >= 2 ? ((payload[0] & 0xFF) << 8) | (payload[1] & 0xFF) : 1005;
                            sendCloseFrame(code == 1005 ? 1000 : code, "");
                            finish();
                            return;
                        case OP_TEXT:
                        case OP_BINARY:
                            if (assembling) {
                                throw new ProtocolException(1002, "New data frame inside a fragmented message.");
                            }
                            assembling = true;
                            assemblingText = opcode == OP_TEXT;
                            message.reset();
                            message.write(payload, 0, payload.length);
                            break;
                        case OP_CONT:
                            if (!assembling) {
                                throw new ProtocolException(1002, "Unexpected continuation frame.");
                            }
                            message.write(payload, 0, payload.length);
                            break;
                        default:
                            throw new ProtocolException(1002, "Unknown opcode " + opcode);
                    }
                    if (!control && fin) {
                        assembling = false;
                        if (assemblingText) {
                            String text = decodeStrict(message.toByteArray());
                            message.reset();
                            this.events.onMessage(text);
                        } else {
                            message.reset(); // binary messages are not part of this protocol
                        }
                    }
                }
            } catch (ProtocolException violation) {
                sendCloseFrame(violation.closeCode, "");
                finish();
            } catch (IOException | RuntimeException failure) {
                finish();
            }
        }

        private int readByte() throws IOException {
            int value = this.in.read();
            if (value < 0) {
                throw new IOException("WebSocket closed by peer.");
            }
            return value;
        }

        private byte[] readFully(int length) throws IOException {
            byte[] buffer = new byte[length];
            int offset = 0;
            while (offset < length) {
                int read = this.in.read(buffer, offset, length - offset);
                if (read < 0) {
                    throw new IOException("WebSocket closed by peer.");
                }
                offset += read;
            }
            return buffer;
        }

        private static String decodeStrict(byte[] bytes) throws ProtocolException {
            try {
                return StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes)).toString();
            } catch (CharacterCodingException invalid) {
                throw new ProtocolException(1007, "Invalid UTF-8 in text message.");
            }
        }
    }
}
