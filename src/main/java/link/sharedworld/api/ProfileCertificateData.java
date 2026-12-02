package link.sharedworld.api;

/**
 * The Mojang-signed profile certificate (1.19+ chat-signing keypair) used for
 * SharedWorld certificate auth: the backend verifies {@code keySignature}
 * (Mojang's SHA1withRSA over uuid + expiry + {@code publicKeyDer}) offline and
 * the client proves possession of {@code privateKey} by signing the challenge
 * nonce. {@code expiresAtEpochMillis} is exactly the value Mojang's signature
 * covers (vanilla signs Instant.toEpochMilli).
 */
public final class ProfileCertificateData {
    private final java.security.PrivateKey privateKey;
    private final byte[] publicKeyDer;
    private final long expiresAtEpochMillis;
    private final byte[] keySignature;

    public ProfileCertificateData(java.security.PrivateKey privateKey, byte[] publicKeyDer, long expiresAtEpochMillis, byte[] keySignature) {
        this.privateKey = privateKey;
        this.publicKeyDer = publicKeyDer;
        this.expiresAtEpochMillis = expiresAtEpochMillis;
        this.keySignature = keySignature;
    }

    public java.security.PrivateKey privateKey() {
        return this.privateKey;
    }

    public byte[] publicKeyDer() {
        return this.publicKeyDer;
    }

    public long expiresAtEpochMillis() {
        return this.expiresAtEpochMillis;
    }

    public byte[] keySignature() {
        return this.keySignature;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ProfileCertificateData other = (ProfileCertificateData) o;
        return java.util.Objects.equals(this.privateKey, other.privateKey) && java.util.Objects.equals(this.publicKeyDer, other.publicKeyDer) && this.expiresAtEpochMillis == other.expiresAtEpochMillis && java.util.Objects.equals(this.keySignature, other.keySignature);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(this.privateKey, this.publicKeyDer, this.expiresAtEpochMillis, this.keySignature);
    }

    @Override
    public String toString() {
        return "ProfileCertificateData[" + "privateKey=" + this.privateKey + ", " + "publicKeyDer=" + this.publicKeyDer + ", " + "expiresAtEpochMillis=" + this.expiresAtEpochMillis + ", " + "keySignature=" + this.keySignature + "]";
    }


}
