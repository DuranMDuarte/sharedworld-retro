package link.sharedworld.api;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.File;
import java.io.FileInputStream;
import java.security.KeyStore;
import java.util.concurrent.TimeUnit;

/** Harness helper: a throwaway self-signed localhost certificate made with keytool. */
public final class TestTls {
    private TestTls() {
    }

    /** One context usable as server (holds the key) and client (trusts the same cert), or null if keytool is missing. */
    public static SSLContext selfSignedLocalhostContext() {
        try {
            File dir = java.nio.file.Files.createTempDirectory("sw-smoke-tls").toFile();
            File store = new File(dir, "ks.p12");
            Process process = new ProcessBuilder("keytool", "-genkeypair", "-alias", "t", "-keyalg", "RSA", "-keysize", "2048",
                    "-validity", "2", "-dname", "CN=localhost", "-ext", "san=dns:localhost,ip:127.0.0.1",
                    "-keystore", store.getPath(), "-storetype", "PKCS12", "-storepass", "changeit", "-keypass", "changeit")
                    .redirectErrorStream(true).start();
            java.io.InputStream out = process.getInputStream();
            while (out.read() >= 0) {
                // drain
            }
            if (!process.waitFor(30, TimeUnit.SECONDS) || process.exitValue() != 0) {
                return null;
            }
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            FileInputStream in = new FileInputStream(store);
            try {
                keyStore.load(in, "changeit".toCharArray());
            } finally {
                in.close();
            }
            KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            kmf.init(keyStore, "changeit".toCharArray());
            TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            tmf.init(keyStore);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
            return context;
        } catch (Exception failure) {
            System.out.println("  (TLS context unavailable: " + failure + ")");
            return null;
        }
    }
}
