package link.sharedworld.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import link.sharedworld.api.SharedWorldApiClient.UploadProgressListener;
import link.sharedworld.util.J8;
import link.sharedworld.util.TransferWatchdog;

import javax.net.ssl.SSLContext;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Standalone smoke test for HttpTransport / ResumableBlobUploader / the download-with-watchdog pattern. */
public final class HttpSmoke {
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

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) >= 0) {
            out.write(b, 0, n);
        }
        return out.toByteArray();
    }

    static void respond(HttpExchange ex, int status, String body, String... headers) throws IOException {
        for (int i = 0; i + 1 < headers.length; i += 2) {
            ex.getResponseHeaders().add(headers[i], headers[i + 1]);
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        if (bytes.length == 0) {
            ex.sendResponseHeaders(status, -1);
        } else {
            ex.sendResponseHeaders(status, bytes.length);
            ex.getResponseBody().write(bytes);
        }
        ex.close();
    }

    static HttpServer newServer(SSLContext tls) throws IOException {
        HttpServer server;
        if (tls == null) {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } else {
            HttpsServer https = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            https.setHttpsConfigurator(new HttpsConfigurator(tls));
            server = https;
        }
        server.setExecutor(Executors.newCachedThreadPool(new ThreadFactory() {
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "smoke-server");
                t.setDaemon(true);
                return t;
            }
        }));
        return server;
    }

    public static void main(String[] args) throws Exception {
        System.out.println("java.version=" + System.getProperty("java.version")
                + " stallTimeoutMs=" + TransferWatchdog.stallTimeoutMillis());
        HttpTransport transport = new HttpTransport();
        HttpServer server = newServer(null);
        final String base = "http://127.0.0.1:" + server.getAddress().getPort();
        installHandlers(server);
        server.start();
        try {
            jsonTests(transport, base);
            uploadTests(transport, base);
            downloadStallTest("plain http", transport, base);
        } finally {
            server.stop(0);
        }

        SSLContext tls = TestTls.selfSignedLocalhostContext();
        if (tls == null) {
            System.out.println("SKIP https tests (no keytool)");
        } else {
            HttpServer secure = newServer(tls);
            installHandlers(secure);
            secure.start();
            try {
                String sbase = "https://localhost:" + secure.getAddress().getPort();
                HttpTransport secureTransport = new HttpTransport(10_000, tls.getSocketFactory(), null);
                HttpTransport.Response r = secureTransport.newCall("POST", sbase + "/json").bodyUtf8("{\"k\":1}")
                        .header("content-type", "application/json").sendForString();
                check("https JSON POST (self-signed, hostname-verified)", r.statusCode() == 201 && r.bodyString().contains("\"k\":1"), r.bodyString());
                downloadStallTest("https (tracked socket abort)", secureTransport, sbase);
            } finally {
                secure.stop(0);
            }
        }
        System.out.println("RESULT passes=" + passes + " failures=" + failures);
        System.exit(failures == 0 ? 0 : 1);
    }

    // ---- server side ----

    static final AtomicInteger CHUNK_REQUESTS = new AtomicInteger();
    static volatile byte[] uploadStore;
    static volatile int uploadStored;
    static final List<String> contentRanges = Collections.synchronizedList(new ArrayList<String>());
    static final byte[] BIG = new byte[8 * 1024 * 1024];
    static final AtomicBoolean stallFirstDownload = new AtomicBoolean(true);
    static volatile String uploadMode = "resume";
    static volatile long uploadTotal;

    static void installHandlers(HttpServer server) {
        new Random(42).nextBytes(BIG);
        server.createContext("/json", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                byte[] body = readAll(ex.getRequestBody());
                String json = "{\"method\":\"" + ex.getRequestMethod() + "\",\"override\":\""
                        + ex.getRequestHeaders().getFirst("X-HTTP-Method-Override") + "\",\"ct\":\""
                        + ex.getRequestHeaders().getFirst("Content-Type") + "\",\"x\":\""
                        + ex.getRequestHeaders().getFirst("X-Test") + "\",\"auth\":\""
                        + ex.getRequestHeaders().getFirst("Authorization") + "\",\"len\":\""
                        + ex.getRequestHeaders().getFirst("Content-Length") + "\",\"k\":"
                        + (body.length == 0 ? "null" : new String(body, StandardCharsets.UTF_8)) + "}";
                respond(ex, 201, json, "Content-Type", "application/json", "ETag", "W/\"abc\"", "Retry-After", "7");
            }
        });
        server.createContext("/etag", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                if ("W/\"v1\"".equals(ex.getRequestHeaders().getFirst("If-None-Match"))) {
                    respond(ex, 304, "");
                } else {
                    respond(ex, 200, "{\"v\":1}", "ETag", "W/\"v1\"");
                }
            }
        });
        server.createContext("/error", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                readAll(ex.getRequestBody());
                respond(ex, 409, "{\"error\":\"conflict\",\"message\":\"nope\"}", "Content-Type", "application/json");
            }
        });
        server.createContext("/hang", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                try {
                    Thread.sleep(8000);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                try {
                    respond(ex, 200, "late");
                } catch (IOException ignored) {
                    // client gone
                }
            }
        });
        server.createContext("/big", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                String range = ex.getRequestHeaders().getFirst("Range");
                long start = 0;
                if (range != null) {
                    start = Long.parseLong(range.substring("bytes=".length(), range.indexOf('-')));
                }
                boolean stall = start == 0 && stallFirstDownload.getAndSet(false);
                if (start > 0) {
                    ex.getResponseHeaders().add("Content-Range", "bytes " + start + "-" + (BIG.length - 1) + "/" + BIG.length);
                    ex.sendResponseHeaders(206, BIG.length - start);
                } else {
                    ex.sendResponseHeaders(200, BIG.length);
                }
                OutputStream out = ex.getResponseBody();
                try {
                    int pos = (int) start;
                    int stallAt = 2 * 1024 * 1024;
                    while (pos < BIG.length) {
                        int n = Math.min(64 * 1024, BIG.length - pos);
                        out.write(BIG, pos, n);
                        pos += n;
                        if (stall && pos >= stallAt) {
                            out.flush();
                            Thread.sleep(25_000); // deliberate stall; the client watchdog must abort us
                        }
                    }
                    out.close();
                } catch (IOException | InterruptedException clientAborted) {
                    // expected for the stalled attempt
                } finally {
                    ex.close();
                }
            }
        });
        server.createContext("/session", new HttpHandler() {
            public void handle(HttpExchange ex) throws IOException {
                String cr = ex.getRequestHeaders().getFirst("Content-Range");
                contentRanges.add(ex.getRequestMethod() + " " + cr);
                int n = CHUNK_REQUESTS.incrementAndGet();
                if ("gone".equals(uploadMode)) {
                    readAll(ex.getRequestBody());
                    respond(ex, 404, "{}");
                    return;
                }
                if ("quota".equals(uploadMode)) {
                    readAll(ex.getRequestBody());
                    respond(ex, 403, "{\"error\":{\"errors\":[{\"reason\":\"storageQuotaExceeded\"}]}}");
                    return;
                }
                if ("hang".equals(uploadMode)) {
                    try {
                        Thread.sleep(10_000);
                    } catch (InterruptedException ignored) {
                        // done
                    }
                    ex.close();
                    return;
                }
                if (cr.startsWith("bytes */")) { // probe
                    readAll(ex.getRequestBody());
                    if (uploadStored >= uploadTotal) {
                        respond(ex, 200, "{}");
                    } else if (uploadStored == 0) {
                        respond(ex, 308, "");
                    } else {
                        respond(ex, 308, "", "Range", "bytes=0-" + (uploadStored - 1));
                    }
                    return;
                }
                // "bytes s-e/total"
                String spec = cr.substring("bytes ".length());
                long s = Long.parseLong(spec.substring(0, spec.indexOf('-')));
                long e = Long.parseLong(spec.substring(spec.indexOf('-') + 1, spec.indexOf('/')));
                long total = Long.parseLong(spec.substring(spec.indexOf('/') + 1));
                if ("stallfirst".equals(uploadMode) && n == 1) {
                    // Accept nothing, answer nothing: the stall watchdog has to abort this attempt.
                    try {
                        Thread.sleep(12_000);
                    } catch (InterruptedException ignored) {
                        // done
                    }
                    ex.close();
                    return;
                }
                byte[] body = readAll(ex.getRequestBody());
                if (body.length != e - s + 1) {
                    respond(ex, 400, "bad length " + body.length);
                    return;
                }
                if ("resume".equals(uploadMode) && s == 262144 && n <= 3 && uploadStored <= 262144 + 1) {
                    // Chunk 2, first time: keep only half the bytes, then fail with 503.
                    int keep = (int) (s + body.length / 2);
                    System.arraycopy(body, 0, uploadStore, (int) s, body.length / 2);
                    uploadStored = keep;
                    respond(ex, 503, "try later");
                    return;
                }
                System.arraycopy(body, 0, uploadStore, (int) s, body.length);
                uploadStored = (int) (e + 1);
                if (e + 1 >= total) {
                    respond(ex, 200, "{\"done\":true}");
                } else {
                    respond(ex, 308, "", "Range", "bytes=0-" + e);
                }
            }
        });
    }

    // ---- tests ----

    static void jsonTests(HttpTransport transport, String base) throws Exception {
        System.out.println("-- JSON request tests");
        HttpTransport.Response r = transport.newCall("POST", base + "/json")
                .timeout(5000).header("accept", "application/json").header("x-test", "hello")
                .header("authorization", "Bearer tok").header("content-type", "application/json")
                .bodyUtf8("{\"a\":\"é€\"}").sendForString();
        String body = r.bodyString();
        check("POST status 201", r.statusCode() == 201, "status=" + r.statusCode());
        check("POST body echoed with UTF-8 intact", body.contains("\"k\":{\"a\":\"é€\"}"), body);
        check("POST request headers delivered", body.contains("\"x\":\"hello\"") && body.contains("\"auth\":\"Bearer tok\"")
                && body.contains("\"ct\":\"application/json\""), body);
        check("response headers case-insensitive (etag/ETAG, retry-after)", "W/\"abc\"".equals(r.header("etag"))
                && "W/\"abc\"".equals(r.header("ETAG")) && "7".equals(r.header("retry-after")), String.valueOf(r.headers()));

        r = transport.newCall("GET", base + "/json").sendForString();
        check("GET without body: no Content-Length sent, null body", r.bodyString().contains("\"k\":null") && r.bodyString().contains("\"len\":\"null\""), r.bodyString());

        r = transport.newCall("DELETE", base + "/json").sendForString();
        check("DELETE method honoured", r.bodyString().contains("\"method\":\"DELETE\""), r.bodyString());

        r = transport.newCall("PUT", base + "/json").sendForString();
        check("PUT noBody sends Content-Length: 0", r.bodyString().contains("\"method\":\"PUT\"") && r.bodyString().contains("\"len\":\"0\""), r.bodyString());

        r = transport.newCall("PATCH", base + "/json").bodyUtf8("{\"p\":1}").header("content-type", "application/json").sendForString();
        boolean viaOverride = r.bodyString().contains("\"override\":\"PATCH\"");
        check("PATCH delivered (" + (viaOverride ? "X-HTTP-Method-Override fallback" : "real PATCH via reflection") + ")",
                r.bodyString().contains("\"method\":\"PATCH\"") || viaOverride, r.bodyString());

        r = transport.newCall("GET", base + "/etag").sendForString();
        String etag = r.header("etag");
        r = transport.newCall("GET", base + "/etag").header("if-none-match", etag).sendForString();
        check("conditional GET: ETag captured, If-None-Match -> 304 with empty body", etag != null && r.statusCode() == 304 && r.bodyString().isEmpty(),
                "etag=" + etag + " status=" + r.statusCode());

        r = transport.newCall("POST", base + "/error").bodyUtf8("{}").sendForString();
        check("4xx status + error body readable (error stream)", r.statusCode() == 409 && r.bodyString().contains("\"conflict\""), r.statusCode() + " " + r.bodyString());

        long t0 = System.nanoTime();
        try {
            transport.newCall("GET", base + "/hang").timeout(600).readTimeout(600).sendForString();
            check("deadline -> SocketTimeoutException", false, "no exception");
        } catch (SocketTimeoutException expected) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check("deadline -> SocketTimeoutException", ms < 3000, ms + " ms: " + expected.getMessage());
        } catch (IOException other) {
            check("deadline -> SocketTimeoutException", false, other.toString());
        }

        // Deadline only (no socket read timeout): the abort path must produce the timeout type.
        t0 = System.nanoTime();
        try {
            transport.newCall("GET", base + "/hang").timeout(600).sendForString();
            check("deadline without read timeout -> SocketTimeoutException", false, "no exception");
        } catch (SocketTimeoutException expected) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check("deadline without read timeout -> SocketTimeoutException", ms < 3000, ms + " ms");
        } catch (IOException other) {
            check("deadline without read timeout -> SocketTimeoutException", false, other.toString());
        }

        final Thread caller = Thread.currentThread();
        Thread interrupter = new Thread(new Runnable() {
            public void run() {
                try {
                    Thread.sleep(400);
                } catch (InterruptedException ignored) {
                    // n/a
                }
                caller.interrupt();
            }
        });
        t0 = System.nanoTime();
        interrupter.start();
        try {
            transport.newCall("GET", base + "/hang").timeout(20_000).sendForString();
            check("interrupt -> InterruptedException", false, "no exception");
        } catch (InterruptedException expected) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            check("interrupt -> InterruptedException", ms < 3000, ms + " ms");
            Thread.interrupted();
        }

        try {
            new HttpTransport(2000).newCall("GET", "http://127.0.0.1:1/").sendForString();
            check("connection refused -> IOException", false, "no exception");
        } catch (java.net.ConnectException expected) {
            check("connection refused -> ConnectException", true, expected.getMessage());
        }
    }

    static void uploadTests(HttpTransport transport, String base) throws Exception {
        System.out.println("-- ResumableBlobUploader tests");
        byte[] data = new byte[1_000_000];
        new Random(7).nextBytes(data);
        Path file = Files.createTempFile("sw-smoke-upload", ".bin");
        Files.write(file, data);
        String url = base + "/session";

        // 1: chunks, a 503 mid-chunk, probe, resume from the server's high-water mark.
        uploadStore = new byte[data.length];
        uploadStored = 0;
        uploadTotal = data.length;
        uploadMode = "resume";
        contentRanges.clear();
        CHUNK_REQUESTS.set(0);
        final List<Long> progress = Collections.synchronizedList(new ArrayList<Long>());
        long t0 = System.nanoTime();
        new ResumableBlobUploader(transport, url, 256 * 1024).upload(file, "application/octet-stream", new UploadProgressListener() {
            public void onBytesTransferred(long done, long total) {
                progress.add(done);
            }
        });
        long ms = (System.nanoTime() - t0) / 1_000_000;
        check("resumable upload: server reassembled identical bytes", Arrays.equals(uploadStore, data), contentRanges.toString());
        boolean probed = false;
        for (String s : contentRanges) {
            probed |= s.startsWith("PUT bytes */");
        }
        check("resumable upload: Content-Range chunks + 503 -> probe (bytes */total) -> resume from 308 Range", probed
                && contentRanges.contains("PUT bytes 0-262143/1000000") && contentRanges.contains("PUT bytes 262144-524287/1000000"), contentRanges + " in " + ms + "ms");
        boolean resumedFromRange = false;
        for (String s : contentRanges) {
            resumedFromRange |= s.startsWith("PUT bytes 393216-");
        }
        check("resumable upload: resumed at server high-water mark 393216 (not restarted)", resumedFromRange, contentRanges.toString());
        check("resumable upload: progress callbacks reach total", !progress.isEmpty() && progress.get(progress.size() - 1) == data.length, "n=" + progress.size() + " last=" + progress.get(progress.size() - 1));

        // 2: 404 -> SessionGoneException, 403 quota -> DriveStorageFullException
        uploadMode = "gone";
        try {
            new ResumableBlobUploader(transport, url, 256 * 1024).upload(file, null, null);
            check("404 -> SessionGoneException", false, "no exception");
        } catch (ResumableBlobUploader.SessionGoneException expected) {
            check("404 -> SessionGoneException", true, expected.getMessage());
        }
        uploadMode = "quota";
        try {
            new ResumableBlobUploader(transport, url, 256 * 1024).upload(file, null, null);
            check("403 storageQuotaExceeded -> DriveStorageFullException", false, "no exception");
        } catch (ResumableBlobUploader.DriveStorageFullException expected) {
            check("403 storageQuotaExceeded -> DriveStorageFullException", true, expected.getMessage());
        }

        // 3: server never answers the first chunk; the stall watchdog must abort and the retry loop resumes.
        uploadStore = new byte[data.length];
        uploadStored = 0;
        uploadMode = "stallfirst";
        contentRanges.clear();
        CHUNK_REQUESTS.set(0);
        t0 = System.nanoTime();
        new ResumableBlobUploader(transport, url, 256 * 1024).upload(file, null, null);
        ms = (System.nanoTime() - t0) / 1_000_000;
        check("upload stall (no response after body) aborted by watchdog, retried, completed", Arrays.equals(uploadStore, data) && ms < 11_000,
                ms + " ms, requests=" + contentRanges);

        // 4: interrupt the uploading thread while the server hangs: cancellation, not a 10s wait.
        uploadMode = "hang";
        final Thread caller = Thread.currentThread();
        Thread interrupter = new Thread(new Runnable() {
            public void run() {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException ignored) {
                    // n/a
                }
                caller.interrupt();
            }
        });
        t0 = System.nanoTime();
        interrupter.start();
        try {
            new ResumableBlobUploader(transport, url, 256 * 1024).upload(file, null, null);
            check("upload cancellation via interrupt", false, "no exception");
        } catch (InterruptedException expected) {
            ms = (System.nanoTime() - t0) / 1_000_000;
            check("upload cancellation via interrupt -> InterruptedException promptly", ms < 3000, ms + " ms");
            Thread.interrupted();
        }
        Files.deleteIfExists(file);
    }

    /** Mirrors SharedWorldApiClient.downloadToFileResumable (same call/watchdog/ProgressInputStream wiring). */
    static long downloadAttempt(HttpTransport transport, String url, Path partial, final boolean[] stalledOut) throws IOException, InterruptedException {
        long resumeOffset = Files.exists(partial) ? Files.size(partial) : 0L;
        HttpTransport.Call call = transport.newCall("GET", url).timeout(30_000).abortable();
        if (resumeOffset > 0) {
            call.header("range", "bytes=" + resumeOffset + "-");
        }
        HttpTransport.Response response = call.send();
        boolean resumed = response.statusCode() == 206 && resumeOffset > 0;
        long remaining = response.headerLong("content-length", -1L);
        try (TransferWatchdog watchdog = TransferWatchdog.watching(call)) {
            UploadProgressListener pulse = (transferred, ignored) -> watchdog.pulse();
            try (InputStream body = new SharedWorldApiClient.ProgressInputStream(response.body(), remaining, pulse);
                 OutputStream output = Files.newOutputStream(partial, java.nio.file.StandardOpenOption.CREATE,
                         java.nio.file.StandardOpenOption.WRITE,
                         resumed ? java.nio.file.StandardOpenOption.APPEND : java.nio.file.StandardOpenOption.TRUNCATE_EXISTING)) {
                J8.transferTo(body, output);
            } catch (IOException e) {
                stalledOut[0] = watchdog.stalled();
                throw e;
            }
        } finally {
            call.close();
        }
        return Files.size(partial);
    }

    static void downloadStallTest(String label, HttpTransport transport, String base) throws Exception {
        System.out.println("-- download stall test: " + label);
        stallFirstDownload.set(true);
        Path partial = Files.createTempFile("sw-smoke-download", ".swpart");
        Files.delete(partial);
        boolean[] stalled = new boolean[1];
        long t0 = System.nanoTime();
        try {
            downloadAttempt(transport, base + "/big", partial, stalled);
            check(label + ": stalled download aborted", false, "completed without error");
        } catch (IOException expected) {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            long got = Files.exists(partial) ? Files.size(partial) : 0;
            check(label + ": stalled read aborted by watchdog in ~stall window (not 25s)", stalled[0] && ms >= 1200 && ms < 8000,
                    "elapsed=" + ms + "ms stalled=" + stalled[0] + " partialBytes=" + got + " err=" + expected);
            check(label + ": partial retained (>= 2MB received before stall)", got >= 2 * 1024 * 1024 && got < BIG.length, "partial=" + got);
        }
        long resumedSize = downloadAttempt(transport, base + "/big", partial, new boolean[1]);
        byte[] result = Files.readAllBytes(partial);
        check(label + ": Range resume (206) completes and file matches source", resumedSize == BIG.length && Arrays.equals(result, BIG), "size=" + resumedSize);
        Files.deleteIfExists(partial);
    }
}
