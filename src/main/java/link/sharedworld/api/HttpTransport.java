package link.sharedworld.api;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocketFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.net.HttpRetryException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Java 8 replacement for {@code java.net.http.HttpClient}, built on
 * {@link HttpURLConnection}.
 *
 * <p>One {@link Call} is one HTTP exchange. Differences from the JDK 11
 * client that the rest of the mod relies on:</p>
 * <ul>
 *   <li>Connect timeout is fixed per transport (10s by default); the
 *       per-call {@link Call#timeout(long)} is a whole-exchange deadline (for
 *       {@link Call#sendForString()} including the body, for
 *       {@link Call#send()} up to the response headers).</li>
 *   <li>{@link Call#send()} / {@link Call#sendForString()} run the exchange on
 *       a worker thread so that the calling thread stays interruptible, like
 *       {@code HttpClient.send}: an interrupt aborts the connection and
 *       rethrows {@link InterruptedException}.</li>
 *   <li>{@link Call#abort()} (also {@link Call#close()}, so a call can be
 *       handed to {@code TransferWatchdog}) tears the connection down from any
 *       thread without blocking; blocked reads and writes fail with an
 *       {@link IOException}. For HTTPS calls marked
 *       {@link Call#abortable()} the raw TCP socket is closed directly, which
 *       is the only reliable way to unblock a thread inside a keep-alive
 *       stream of {@code HttpURLConnection}.</li>
 *   <li>Redirects are never followed (the old client used Redirect.NEVER;
 *       resumable uploads answer with 308 and must see it).</li>
 *   <li>Timeouts surface as {@link SocketTimeoutException}.</li>
 * </ul>
 */
public final class HttpTransport {
    public static final int DEFAULT_CONNECT_TIMEOUT_MS = 10_000;

    private static final AtomicInteger THREAD_COUNTER = new AtomicInteger();
    private static final ExecutorService WORKERS = Executors.newCachedThreadPool(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "sharedworld-http-" + THREAD_COUNTER.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    });
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "sharedworld-http-deadline");
            thread.setDaemon(true);
            return thread;
        }
    });

    private final int connectTimeoutMs;
    private final SSLSocketFactory sslSocketFactory;
    private final HostnameVerifier hostnameVerifier;

    public HttpTransport() {
        this(DEFAULT_CONNECT_TIMEOUT_MS, null, null);
    }

    public HttpTransport(int connectTimeoutMs) {
        this(connectTimeoutMs, null, null);
    }

    /** The factory/verifier overrides exist for tests with self-signed certificates; pass null in production. */
    public HttpTransport(int connectTimeoutMs, SSLSocketFactory sslSocketFactory, HostnameVerifier hostnameVerifier) {
        this.connectTimeoutMs = connectTimeoutMs;
        this.sslSocketFactory = sslSocketFactory;
        this.hostnameVerifier = hostnameVerifier;
    }

    public Call newCall(String method, String url) {
        return new Call(method, url);
    }

    /** A completed response. {@link #body()} streams unless the call used {@link Call#sendForString()}. */
    public static final class Response implements Closeable {
        private final int statusCode;
        private final Map<String, List<String>> headers;
        private final InputStream body;
        private final String bodyText;

        Response(int statusCode, Map<String, List<String>> headers, InputStream body, String bodyText) {
            this.statusCode = statusCode;
            this.headers = headers;
            this.body = body;
            this.bodyText = bodyText;
        }

        public int statusCode() {
            return this.statusCode;
        }

        /** Case-insensitive view of all response headers. */
        public Map<String, List<String>> headers() {
            return this.headers;
        }

        /** First value of the header or null. */
        public String header(String name) {
            List<String> values = this.headers.get(name);
            return values == null || values.isEmpty() ? null : values.get(0);
        }

        public long headerLong(String name, long fallback) {
            String value = header(name);
            if (value == null) {
                return fallback;
            }
            try {
                return Long.parseLong(value.trim());
            } catch (NumberFormatException exception) {
                return fallback;
            }
        }

        /** The live body stream (never null; empty when there is no body). */
        public InputStream body() {
            return this.body;
        }

        /** The body decoded as text: pre-read by sendForString, otherwise read (and closed) now. */
        public String bodyString() throws IOException {
            if (this.bodyText != null) {
                return this.bodyText;
            }
            try (InputStream input = this.body) {
                return decode(readLimited(input, Integer.MAX_VALUE), header("content-type"));
            }
        }

        @Override
        public void close() {
            try {
                this.body.close();
            } catch (IOException ignored) {
                // Best effort.
            }
        }
    }

    /** One HTTP exchange. Not reusable. */
    public final class Call implements Closeable {
        private final String method;
        private final String url;
        private final Map<String, String> headers = new LinkedHashMap<String, String>();
        private byte[] bodyBytes;
        private InputStream bodyStream;
        private long bodyLength = -1L;
        private long timeoutMs;
        private int readTimeoutMs;
        private boolean abortable;

        private volatile HttpURLConnection connection;
        private volatile boolean aborted;
        private volatile boolean timedOut;
        private final List<Socket> trackedSockets = new ArrayList<Socket>();

        private Call(String method, String url) {
            this.method = method;
            this.url = url;
        }

        /** Sets a header, replacing an earlier value of the same name. */
        public Call header(String name, String value) {
            if (name != null && value != null && !isRestricted(name)) {
                this.headers.put(name, value);
            }
            return this;
        }

        public Call headers(Map<String, String> values) {
            if (values != null) {
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    header(entry.getKey(), entry.getValue());
                }
            }
            return this;
        }

        public Call body(byte[] bytes) {
            this.bodyBytes = bytes;
            this.bodyStream = null;
            return this;
        }

        public Call bodyUtf8(String text) {
            return body(text.getBytes(StandardCharsets.UTF_8));
        }

        /**
         * Streams the body from {@code stream}, which is closed once the exchange
         * ends. A non-negative length is sent as Content-Length (no buffering in
         * memory); a negative one uses chunked transfer encoding.
         */
        public Call body(InputStream stream, long length) {
            this.bodyStream = stream;
            this.bodyLength = length;
            this.bodyBytes = null;
            return this;
        }

        /** Whole-exchange deadline in milliseconds (0 = none). Expiry yields a SocketTimeoutException. */
        public Call timeout(long millis) {
            this.timeoutMs = Math.max(0L, millis);
            return this;
        }

        /** Socket read timeout in milliseconds (0 = none). */
        public Call readTimeout(int millis) {
            this.readTimeoutMs = Math.max(0, millis);
            return this;
        }

        /**
         * Marks a long transfer whose in-flight I/O must be killable by
         * {@link #abort()} (stall watchdog). Uses a private TLS socket factory for
         * this call, which also means its connection is not pooled.
         */
        public Call abortable() {
            this.abortable = true;
            return this;
        }

        /** Executes the exchange and returns once the response headers arrived; the body is streamed. */
        public Response send() throws IOException, InterruptedException {
            return run(false);
        }

        /** Executes the exchange and reads the whole body as text. */
        public Response sendForString() throws IOException, InterruptedException {
            return run(true);
        }

        public boolean aborted() {
            return this.aborted;
        }

        /**
         * Tears the exchange down from any thread; never blocks. Safe to call
         * repeatedly and after completion.
         */
        public void abort() {
            this.aborted = true;
            final HttpURLConnection current = this.connection;
            List<Socket> sockets;
            synchronized (this.trackedSockets) {
                sockets = new ArrayList<Socket>(this.trackedSockets);
            }
            for (Socket socket : sockets) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // Closing is the goal.
                }
            }
            if (current != null) {
                // disconnect() can wait on a lock held by a thread blocked in a
                // read, so it never runs on the caller (often the watchdog thread).
                try {
                    WORKERS.execute(new Runnable() {
                        @Override
                        public void run() {
                            current.disconnect();
                        }
                    });
                } catch (RuntimeException ignored) {
                    // Executor shut down.
                }
            }
        }

        @Override
        public void close() {
            abort();
        }

        private Response run(final boolean readBody) throws IOException, InterruptedException {
            Future<Response> future = WORKERS.submit(new Callable<Response>() {
                @Override
                public Response call() throws Exception {
                    return exchange(readBody);
                }
            });
            try {
                return future.get();
            } catch (InterruptedException interrupted) {
                abort();
                future.cancel(true);
                throw interrupted;
            } catch (ExecutionException failure) {
                Throwable cause = failure.getCause();
                if (cause instanceof IOException) {
                    throw (IOException) cause;
                }
                if (cause instanceof RuntimeException) {
                    throw (RuntimeException) cause;
                }
                if (cause instanceof Error) {
                    throw (Error) cause;
                }
                throw new IOException("HTTP exchange failed.", cause);
            }
        }

        private Response exchange(boolean readBody) throws IOException {
            ScheduledFuture<?> deadline = null;
            if (this.timeoutMs > 0L) {
                deadline = TIMER.schedule(new Runnable() {
                    @Override
                    public void run() {
                        Call.this.timedOut = true;
                        Call.this.abort();
                    }
                }, this.timeoutMs, TimeUnit.MILLISECONDS);
            }
            boolean succeeded = false;
            try {
                Response response = doExchange(readBody);
                succeeded = true;
                return response;
            } catch (IOException failure) {
                if (this.timedOut && !(failure instanceof SocketTimeoutException)) {
                    SocketTimeoutException timeout = new SocketTimeoutException("HTTP request timed out after " + this.timeoutMs + " ms");
                    timeout.initCause(failure);
                    throw timeout;
                }
                throw failure;
            } finally {
                if (deadline != null) {
                    deadline.cancel(false);
                }
                if (!succeeded) {
                    abort();
                }
            }
        }

        private Response doExchange(boolean readBody) throws IOException {
            URL target = new URL(this.url);
            java.net.URLConnection raw = target.openConnection();
            if (!(raw instanceof HttpURLConnection)) {
                throw new IOException("Unsupported URL scheme: " + target.getProtocol());
            }
            HttpURLConnection connection = (HttpURLConnection) raw;
            this.connection = connection;
            if (this.aborted) {
                throw new IOException("HTTP request aborted.");
            }
            if (connection instanceof HttpsURLConnection) {
                HttpsURLConnection https = (HttpsURLConnection) connection;
                SSLSocketFactory base = HttpTransport.this.sslSocketFactory;
                if (this.abortable) {
                    https.setSSLSocketFactory(new TrackingSocketFactory(base != null ? base : (SSLSocketFactory) SSLSocketFactory.getDefault(), this));
                } else if (base != null) {
                    https.setSSLSocketFactory(base);
                }
                if (HttpTransport.this.hostnameVerifier != null) {
                    https.setHostnameVerifier(HttpTransport.this.hostnameVerifier);
                }
            }
            connection.setConnectTimeout(connectTimeoutMs);
            connection.setReadTimeout(this.readTimeoutMs);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            if (!applyMethod(connection)) {
                // PATCH is unsupported by HttpURLConnection and cannot be forced on this JVM
                // (Java 12+ blocks the reflective workaround): speak HTTP directly instead.
                connection.disconnect();
                return patchOverSocket(target, readBody);
            }
            if (!this.headers.containsKey("accept") && !hasHeaderIgnoreCase("accept")) {
                connection.setRequestProperty("Accept", "*/*");
            }
            // Cloudflare rejects the default "Java/1.8" agent with error 1010.
            if (!hasHeaderIgnoreCase("user-agent")) {
                connection.setRequestProperty("User-Agent", "SharedWorldRetro/1.0 (Minecraft 1.12.2; Forge)");
            }
            for (Map.Entry<String, String> header : this.headers.entrySet()) {
                connection.setRequestProperty(header.getKey(), header.getValue());
            }

            boolean writeMethod = !"GET".equals(this.method) && !"HEAD".equals(this.method)
                    && !"DELETE".equals(this.method) && !"OPTIONS".equals(this.method);
            int status;
            try {
                if (this.bodyStream != null) {
                    connection.setDoOutput(true);
                    if (this.bodyLength >= 0L) {
                        connection.setFixedLengthStreamingMode(this.bodyLength);
                    } else {
                        connection.setChunkedStreamingMode(64 * 1024);
                    }
                    streamBody(connection);
                } else if (this.bodyBytes != null && this.bodyBytes.length > 0) {
                    // Small buffered body: leaves the JDK free to retry on a stale keep-alive socket.
                    connection.setDoOutput(true);
                    OutputStream out = connection.getOutputStream();
                    try {
                        out.write(this.bodyBytes);
                    } finally {
                        out.close();
                    }
                } else if (writeMethod) {
                    // noBody on PUT/POST/PATCH: explicit Content-Length: 0.
                    connection.setDoOutput(true);
                    connection.setFixedLengthStreamingMode(0);
                    connection.getOutputStream().close();
                }
                status = connection.getResponseCode();
            } catch (HttpRetryException retry) {
                // Streaming mode + 401: the JDK refuses to expose headers/body.
                status = retry.responseCode();
                if (status <= 0) {
                    throw retry;
                }
                return new Response(status, Collections.<String, List<String>>emptyMap(),
                        new ByteArrayInputStream(new byte[0]), "");
            }

            if (this.abortable && !(connection instanceof HttpsURLConnection)) {
                trackPlainSocket(connection);
            }

            Map<String, List<String>> responseHeaders = new TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER);
            for (Map.Entry<String, List<String>> entry : connection.getHeaderFields().entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    responseHeaders.put(entry.getKey(), Collections.unmodifiableList(new ArrayList<String>(entry.getValue())));
                }
            }
            Map<String, List<String>> view = Collections.unmodifiableMap(responseHeaders);

            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            if (stream == null) {
                stream = new ByteArrayInputStream(new byte[0]);
            }
            InputStream guarded = new GuardedInputStream(stream, this);
            if (readBody) {
                try {
                    String contentType = view.containsKey("Content-Type") ? view.get("Content-Type").get(0) : null;
                    String text = decode(readLimited(guarded, Integer.MAX_VALUE), contentType);
                    return new Response(status, view, new ByteArrayInputStream(new byte[0]), text);
                } finally {
                    try {
                        guarded.close();
                    } catch (IOException ignored) {
                        // Body already consumed.
                    }
                }
            }
            return new Response(status, view, guarded, null);
        }

        private void streamBody(HttpURLConnection connection) throws IOException {
            InputStream source = this.bodyStream;
            try {
                OutputStream out = connection.getOutputStream();
                boolean writeFailed = false;
                try {
                    byte[] buffer = new byte[64 * 1024];
                    while (true) {
                        int read = source.read(buffer);
                        if (read < 0) {
                            break;
                        }
                        try {
                            out.write(buffer, 0, read);
                        } catch (IOException failure) {
                            writeFailed = true;
                            throw failure;
                        }
                    }
                } catch (IOException failure) {
                    if (writeFailed && !this.aborted && !this.timedOut) {
                        // The server may have answered before consuming the body
                        // (404/403/401); if a response is readable, report that
                        // instead of the broken pipe.
                        try {
                            if (connection.getResponseCode() > 0) {
                                return;
                            }
                        } catch (IOException ignored) {
                            // Fall through to the write failure.
                        }
                    }
                    throw failure;
                } finally {
                    try {
                        out.close();
                    } catch (IOException ignored) {
                        // A failed close after a failed write is noise; a clean-path failure
                        // surfaces through getResponseCode.
                    }
                }
            } finally {
                try {
                    source.close();
                } catch (IOException ignored) {
                    // Source is read-only.
                }
            }
        }

        /** Returns false when PATCH could not be set natively and the raw-socket path must be used. */
        private boolean applyMethod(HttpURLConnection connection) throws IOException {
            try {
                connection.setRequestMethod(this.method);
                return true;
            } catch (java.net.ProtocolException unsupported) {
                if (!"PATCH".equals(this.method)) {
                    throw unsupported;
                }
            }
            // HttpURLConnection has no PATCH. On Java 8 (the Minecraft 1.12.2 runtime) the private
            // method field can be set reflectively; newer JVMs block that.
            return forceMethodReflectively(connection, this.method);
        }

        /** Minimal HTTP/1.1 client for PATCH requests with a small buffered body. */
        private Response patchOverSocket(URL target, boolean readBody) throws IOException {
            if (this.bodyStream != null) {
                throw new IOException("PATCH with a streamed body is not supported.");
            }
            boolean https = "https".equalsIgnoreCase(target.getProtocol());
            String host = target.getHost();
            int port = target.getPort() >= 0 ? target.getPort() : (https ? 443 : 80);
            String path = target.getFile();
            if (path == null || path.isEmpty()) {
                path = "/";
            }
            java.net.Socket socket = new java.net.Socket();
            try {
                socket.connect(new java.net.InetSocketAddress(host, port), connectTimeoutMs);
                socket.setSoTimeout(this.readTimeoutMs);
                if (https) {
                    SSLSocketFactory factory = HttpTransport.this.sslSocketFactory != null
                            ? HttpTransport.this.sslSocketFactory
                            : (SSLSocketFactory) SSLSocketFactory.getDefault();
                    javax.net.ssl.SSLSocket ssl = (javax.net.ssl.SSLSocket) factory.createSocket(socket, host, port, true);
                    if (HttpTransport.this.hostnameVerifier == null) {
                        javax.net.ssl.SSLParameters parameters = ssl.getSSLParameters();
                        parameters.setEndpointIdentificationAlgorithm("HTTPS");
                        ssl.setSSLParameters(parameters);
                    }
                    ssl.startHandshake();
                    if (HttpTransport.this.hostnameVerifier != null
                            && !HttpTransport.this.hostnameVerifier.verify(host, ssl.getSession())) {
                        throw new javax.net.ssl.SSLPeerUnverifiedException("Hostname verification failed for " + host);
                    }
                    socket = ssl;
                }
                byte[] body = this.bodyBytes == null ? new byte[0] : this.bodyBytes;
                StringBuilder head = new StringBuilder();
                head.append("PATCH ").append(path).append(" HTTP/1.1\r\n");
                head.append("Host: ").append(host);
                if (target.getPort() >= 0) {
                    head.append(':').append(port);
                }
                head.append("\r\n");
                if (!hasHeaderIgnoreCase("accept")) {
                    head.append("Accept: */*\r\n");
                }
                if (!hasHeaderIgnoreCase("user-agent")) {
                    head.append("User-Agent: SharedWorldRetro/1.0 (Minecraft 1.12.2; Forge)\r\n");
                }
                for (Map.Entry<String, String> header : this.headers.entrySet()) {
                    if (!isRestricted(header.getKey())) {
                        head.append(header.getKey()).append(": ").append(header.getValue()).append("\r\n");
                    }
                }
                head.append("Accept-Encoding: identity\r\n");
                head.append("Connection: close\r\n");
                head.append("Content-Length: ").append(body.length).append("\r\n\r\n");
                OutputStream out = socket.getOutputStream();
                out.write(head.toString().getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
                out.write(body);
                out.flush();

                InputStream in = new java.io.BufferedInputStream(socket.getInputStream());
                String statusLine = readHttpLine(in);
                String[] parts = statusLine == null ? new String[0] : statusLine.split(" ", 3);
                if (parts.length < 2 || !parts[0].startsWith("HTTP/")) {
                    throw new IOException("Malformed HTTP response: " + statusLine);
                }
                int status;
                try {
                    status = Integer.parseInt(parts[1].trim());
                } catch (NumberFormatException bad) {
                    throw new IOException("Malformed HTTP status: " + statusLine);
                }
                Map<String, List<String>> responseHeaders = new TreeMap<String, List<String>>(String.CASE_INSENSITIVE_ORDER);
                String line;
                while ((line = readHttpLine(in)) != null && !line.isEmpty()) {
                    int colon = line.indexOf(':');
                    if (colon > 0) {
                        String name = line.substring(0, colon).trim();
                        String value = line.substring(colon + 1).trim();
                        List<String> values = responseHeaders.get(name);
                        if (values == null) {
                            values = new ArrayList<String>();
                            responseHeaders.put(name, values);
                        }
                        values.add(value);
                    }
                }
                byte[] payload = new byte[0];
                if (status >= 200 && status != 204 && status != 304) {
                    List<String> encoding = responseHeaders.get("Transfer-Encoding");
                    List<String> length = responseHeaders.get("Content-Length");
                    if (encoding != null && !encoding.isEmpty() && encoding.get(0).toLowerCase(Locale.ROOT).contains("chunked")) {
                        payload = readChunked(in);
                    } else if (length != null && !length.isEmpty()) {
                        payload = readFixed(in, Long.parseLong(length.get(0).trim()));
                    } else {
                        payload = readLimited(in, Integer.MAX_VALUE);
                    }
                }
                Map<String, List<String>> view = Collections.unmodifiableMap(responseHeaders);
                if (readBody) {
                    String contentType = view.containsKey("Content-Type") ? view.get("Content-Type").get(0) : null;
                    return new Response(status, view, new ByteArrayInputStream(new byte[0]), decode(payload, contentType));
                }
                return new Response(status, view, new ByteArrayInputStream(payload), null);
            } finally {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // Nothing left to do.
                }
            }
        }

        private boolean hasHeaderIgnoreCase(String name) {
            for (String key : this.headers.keySet()) {
                if (key.equalsIgnoreCase(name)) {
                    return true;
                }
            }
            return false;
        }

        /**
         * Plain-http connections (dev backends only; production is https) have no
         * socket-factory hook, and HttpURLConnection.disconnect() cannot unblock a
         * thread inside the body stream's synchronized read. Best effort: pull the
         * socket out of the JDK client reflectively (works on Java 8, the target
         * runtime; silently skipped where the JVM forbids it).
         */
        private void trackPlainSocket(HttpURLConnection connection) {
            try {
                Field http = findField(connection.getClass(), "http");
                if (http == null) {
                    return;
                }
                Object client = http.get(connection);
                Field socketField = client == null ? null : findField(client.getClass(), "serverSocket");
                if (socketField == null) {
                    return;
                }
                Object socket = socketField.get(client);
                if (socket instanceof Socket) {
                    track((Socket) socket);
                }
            } catch (Exception | LinkageError unavailable) {
                // Falls back to disconnect() only.
            }
        }

        void track(Socket socket) {
            synchronized (this.trackedSockets) {
                this.trackedSockets.add(socket);
            }
            if (this.aborted) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // Closing is the goal.
                }
            }
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException next) {
                // keep climbing
            }
        }
        return null;
    }

    private static boolean forceMethodReflectively(HttpURLConnection connection, String method) {
        try {
            Field field = HttpURLConnection.class.getDeclaredField("method");
            field.setAccessible(true);
            field.set(connection, method);
            try {
                Field delegateField = connection.getClass().getDeclaredField("delegate");
                delegateField.setAccessible(true);
                Object delegate = delegateField.get(connection);
                if (delegate instanceof HttpURLConnection) {
                    field.set(delegate, method);
                }
            } catch (NoSuchFieldException plainHttp) {
                // Plain http connections have no delegate.
            }
            return method.equals(connection.getRequestMethod());
        } catch (Exception | LinkageError failure) {
            return false;
        }
    }

    private static boolean isRestricted(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        // The JDK ignores (and the old client rejected) these.
        return "content-length".equals(lower) || "host".equals(lower) || "connection".equals(lower)
                || "expect".equals(lower) || "upgrade".equals(lower) || "transfer-encoding".equals(lower);
    }

    /** Body stream that reports an explicit abort instead of a silent EOF (MeteredStream returns -1 once closed). */
    private static final class GuardedInputStream extends InputStream {
        private final InputStream delegate;
        private final Call call;

        GuardedInputStream(InputStream delegate, Call call) {
            this.delegate = delegate;
            this.call = call;
        }

        private void checkAborted() throws IOException {
            if (this.call.aborted) {
                throw new IOException(this.call.timedOut ? "HTTP request timed out." : "HTTP transfer aborted.");
            }
        }

        @Override
        public int read() throws IOException {
            checkAborted();
            int value;
            try {
                value = this.delegate.read();
            } catch (IOException failure) {
                checkAborted();
                throw failure;
            }
            if (value < 0) {
                checkAborted();
            }
            return value;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            checkAborted();
            int read;
            try {
                read = this.delegate.read(buffer, offset, length);
            } catch (IOException failure) {
                checkAborted();
                throw failure;
            }
            if (read < 0) {
                checkAborted();
            }
            return read;
        }

        @Override
        public int available() throws IOException {
            return this.call.aborted ? 0 : this.delegate.available();
        }

        @Override
        public void close() throws IOException {
            if (this.call.aborted) {
                return;
            }
            this.delegate.close();
        }
    }

    /** Delegating factory that records the raw TCP sockets of one call so abort can close them directly. */
    private static final class TrackingSocketFactory extends SSLSocketFactory {
        private final SSLSocketFactory delegate;
        private final Call call;

        TrackingSocketFactory(SSLSocketFactory delegate, Call call) {
            this.delegate = delegate;
            this.call = call;
        }

        private <T extends Socket> T tracked(T socket) {
            this.call.track(socket);
            return socket;
        }

        @Override
        public String[] getDefaultCipherSuites() {
            return this.delegate.getDefaultCipherSuites();
        }

        @Override
        public String[] getSupportedCipherSuites() {
            return this.delegate.getSupportedCipherSuites();
        }

        @Override
        public Socket createSocket(Socket socket, String host, int port, boolean autoClose) throws IOException {
            this.call.track(socket);
            return tracked(this.delegate.createSocket(socket, host, port, autoClose));
        }

        @Override
        public Socket createSocket() throws IOException {
            return tracked(this.delegate.createSocket());
        }

        @Override
        public Socket createSocket(String host, int port) throws IOException {
            return tracked(this.delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
            return tracked(this.delegate.createSocket(host, port, localHost, localPort));
        }

        @Override
        public Socket createSocket(InetAddress host, int port) throws IOException {
            return tracked(this.delegate.createSocket(host, port));
        }

        @Override
        public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
            return tracked(this.delegate.createSocket(address, port, localAddress, localPort));
        }
    }

    private static String readHttpLine(InputStream in) throws IOException {
        StringBuilder line = new StringBuilder();
        int value;
        while ((value = in.read()) != -1) {
            if (value == '\n') {
                int end = line.length();
                if (end > 0 && line.charAt(end - 1) == '\r') {
                    line.setLength(end - 1);
                }
                return line.toString();
            }
            line.append((char) value);
        }
        return line.length() == 0 ? null : line.toString();
    }

    private static byte[] readFixed(InputStream in, long length) throws IOException {
        if (length < 0 || length > Integer.MAX_VALUE) {
            throw new IOException("Unsupported Content-Length: " + length);
        }
        byte[] data = new byte[(int) length];
        int offset = 0;
        while (offset < data.length) {
            int read = in.read(data, offset, data.length - offset);
            if (read < 0) {
                throw new IOException("Connection closed before the full response body arrived.");
            }
            offset += read;
        }
        return data;
    }

    private static byte[] readChunked(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream result = new java.io.ByteArrayOutputStream();
        while (true) {
            String sizeLine = readHttpLine(in);
            if (sizeLine == null) {
                throw new IOException("Connection closed inside a chunked response.");
            }
            int semicolon = sizeLine.indexOf(';');
            String hex = (semicolon >= 0 ? sizeLine.substring(0, semicolon) : sizeLine).trim();
            long size = Long.parseLong(hex, 16);
            if (size == 0) {
                while (true) {
                    String trailer = readHttpLine(in);
                    if (trailer == null || trailer.isEmpty()) {
                        break;
                    }
                }
                return result.toByteArray();
            }
            result.write(readFixed(in, size), 0, (int) size);
            readHttpLine(in);
        }
    }

    private static byte[] readLimited(InputStream input, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        while (out.size() < limit) {
            int read = input.read(buffer, 0, Math.min(buffer.length, limit - out.size()));
            if (read < 0) {
                break;
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    private static String decode(byte[] bytes, String contentType) {
        Charset charset = StandardCharsets.UTF_8;
        if (contentType != null) {
            int index = contentType.toLowerCase(Locale.ROOT).indexOf("charset=");
            if (index >= 0) {
                String name = contentType.substring(index + 8).trim();
                int end = name.indexOf(';');
                if (end >= 0) {
                    name = name.substring(0, end);
                }
                name = name.replace("\"", "").trim();
                try {
                    charset = Charset.forName(name);
                } catch (RuntimeException unknown) {
                    charset = StandardCharsets.UTF_8;
                }
            }
        }
        return new String(bytes, charset);
    }
}
