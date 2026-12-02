package link.sharedworld.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * Fetches the Mojang-signed profile certificate (the 1.19+ chat-signing keypair) straight from
 * the Minecraft services API. Minecraft 1.12.2 predates profile keys and has no client code for
 * them, but the endpoint only needs a valid access token, so the SharedWorld certificate-auth
 * handshake works unchanged: the backend checks Mojang's signature offline and the client proves
 * possession of the private key.
 */
public final class ProfileCertificateFetcher {
    static final String DEFAULT_ENDPOINT = "https://api.minecraftservices.com/player/certificates";
    private static final int TIMEOUT_MILLIS = 10_000;
    /** Never hand out a certificate that is about to lapse mid-session. */
    private static final long MIN_REMAINING_MILLIS = 60L * 60L * 1000L;

    private final String endpoint;
    private ProfileCertificateData cached;
    private String cachedToken;
    private volatile String lastFailure;
    /** After an HTTP 429 no request is sent until this instant (epoch millis). */
    private long blockedUntil;

    /** Why the last fetch produced no certificate (null when it succeeded); shown to the user and logged. */
    public String lastFailure() {
        return this.lastFailure;
    }

    public ProfileCertificateFetcher() {
        this(DEFAULT_ENDPOINT);
    }

    public ProfileCertificateFetcher(String endpoint) {
        this.endpoint = endpoint;
    }

    /** Returns the certificate for the token, empty when the account has none (offline or no multiplayer permission). */
    public Optional<ProfileCertificateData> fetch(String accessToken) throws IOException {
        return fetch(accessToken, null);
    }

    /**
     * Same as {@link #fetch(String)}, but the raw response is kept in cacheFile (like vanilla's
     * profilekeys folder) so restarts reuse the certificate instead of hitting Mojang's rate limit.
     */
    public synchronized Optional<ProfileCertificateData> fetch(String accessToken, java.nio.file.Path cacheFile) throws IOException {
        if (accessToken == null || accessToken.isEmpty() || "0".equals(accessToken) || "FML".equals(accessToken)
                || accessToken.length() < 40) {
            this.lastFailure = "the game session is offline (access token is a placeholder). "
                    + "Start the game from the launcher signed in to a Microsoft account, not from runClient/an IDE or an offline profile.";
            return Optional.empty();
        }
        long now = System.currentTimeMillis();
        if (this.cached != null && accessToken.equals(this.cachedToken)
                && this.cached.expiresAtEpochMillis() - now > MIN_REMAINING_MILLIS) {
            return Optional.of(this.cached);
        }
        if (cacheFile != null && java.nio.file.Files.isRegularFile(cacheFile)) {
            try {
                String saved = new String(java.nio.file.Files.readAllBytes(cacheFile), StandardCharsets.UTF_8);
                ProfileCertificateData fromDisk = parse(saved);
                if (fromDisk.expiresAtEpochMillis() - now > MIN_REMAINING_MILLIS) {
                    this.cached = fromDisk;
                    this.cachedToken = accessToken;
                    this.lastFailure = null;
                    return Optional.of(fromDisk);
                }
            } catch (GeneralSecurityException | IOException | RuntimeException ignored) {
                // unreadable or stale cache: fall through to a fresh request
            }
        }
        if (now < this.blockedUntil) {
            if (this.lastFailure == null) {
                this.lastFailure = "the previous request failed (see logs/latest.log); retrying in "
                        + ((this.blockedUntil - now) / 1000L + 1L) + " seconds.";
            }
            return Optional.empty();
        }
        this.lastFailure = null;
        HttpURLConnection connection = (HttpURLConnection) new URL(this.endpoint).openConnection();
        connection.setRequestProperty("User-Agent", "SharedWorldRetro/1.0 (Minecraft 1.12.2; Forge)");
        try {
            connection.setConnectTimeout(TIMEOUT_MILLIS);
            connection.setReadTimeout(TIMEOUT_MILLIS);
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + accessToken);
            connection.setRequestProperty("Accept", "application/json");
            // Without this, HttpURLConnection sends application/x-www-form-urlencoded and Mojang answers HTTP 415.
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(0);
            connection.getOutputStream().close();
            int status = connection.getResponseCode();
            if (status == 429) {
                long waitSeconds = 120L;
                try {
                    String retryAfter = connection.getHeaderField("Retry-After");
                    if (retryAfter != null) {
                        waitSeconds = Math.max(30L, Math.min(900L, Long.parseLong(retryAfter.trim())));
                    }
                } catch (NumberFormatException ignored) {
                }
                this.blockedUntil = System.currentTimeMillis() + waitSeconds * 1000L;
                this.lastFailure = "Minecraft services is rate-limiting profile key requests (HTTP 429). "
                        + "Wait about " + waitSeconds + " seconds and try again; the mod will not ask again until then.";
                return Optional.empty();
            }
            if (status != 429 && status / 100 != 2) {
                // The push channel retries every few seconds; do not hammer Mojang into a 429.
                this.blockedUntil = System.currentTimeMillis() + 30_000L;
            }
            if (status == 401 || status == 403 || status == 404) {
                this.lastFailure = "Minecraft services answered HTTP " + status + " for the profile certificate "
                        + (status == 401 ? "(the login token expired or is invalid: close the launcher, sign in again and restart the game)"
                        : status == 403 ? "(this account may not have multiplayer/online chat permission)" : "(profile not found)")
                        + ".";
                return Optional.empty();
            }
            if (status / 100 != 2) {
                throw new IOException("Minecraft services returned HTTP " + status + " for the profile certificate");
            }
            String body = readAll(connection.getInputStream());
            ProfileCertificateData parsed = parse(body);
            this.cached = parsed;
            this.cachedToken = accessToken;
            if (cacheFile != null) {
                try {
                    java.nio.file.Files.createDirectories(cacheFile.getParent());
                    java.nio.file.Files.write(cacheFile, body.getBytes(StandardCharsets.UTF_8));
                } catch (IOException ignored) {
                    // the cache is only an optimisation
                }
            }
            return Optional.of(parsed);
        } catch (GeneralSecurityException exception) {
            throw new IOException("Minecraft services returned an unreadable profile certificate", exception);
        } finally {
            connection.disconnect();
        }
    }

    static ProfileCertificateData parse(String json) throws GeneralSecurityException, IOException {
        JsonElement root = new JsonParser().parse(json);
        if (!root.isJsonObject()) {
            throw new IOException("profile certificate response is not an object");
        }
        JsonObject object = root.getAsJsonObject();
        JsonObject keyPair = object.getAsJsonObject("keyPair");
        if (keyPair == null || !keyPair.has("privateKey") || !keyPair.has("publicKey")) {
            throw new IOException("profile certificate response has no key pair");
        }
        // Mojang labels the private key "RSA PRIVATE KEY" but the payload is PKCS#8, and the public
        // key is X.509 SubjectPublicKeyInfo; the base64 bodies are exactly what the backend verifies.
        byte[] privateDer = pemBody(keyPair.get("privateKey").getAsString());
        byte[] publicDer = pemBody(keyPair.get("publicKey").getAsString());
        PrivateKey privateKey = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(privateDer));
        // The backend verifies Mojang's V2 signature (uuid + expiry + public key); V1 covers a
        // different payload and would be rejected.
        JsonElement signature = object.get("publicKeySignatureV2");
        if (signature == null || signature.isJsonNull()) {
            throw new IOException("profile certificate response has no V2 key signature");
        }
        byte[] keySignature = Base64.getMimeDecoder().decode(signature.getAsString());
        long expires = Instant.parse(object.get("expiresAt").getAsString()).toEpochMilli();
        return new ProfileCertificateData(privateKey, publicDer, expires, keySignature);
    }

    private static byte[] pemBody(String pem) {
        String body = pem.replaceAll("-----(BEGIN|END)[A-Z ]+-----", "").replaceAll("\\s", "");
        return Base64.getDecoder().decode(body);
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) >= 0) {
            out.write(buffer, 0, read);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
