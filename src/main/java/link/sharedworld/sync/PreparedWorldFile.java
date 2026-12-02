package link.sharedworld.sync;

import link.sharedworld.api.SharedWorldModels.LocalFileDescriptorDto;

import java.nio.file.Path;

public final class PreparedWorldFile {
    private final Path sourcePath;
    private final String relativePath;
    private final String hash;
    private final long size;
    private final long compressedSize;
    private final String contentType;
    private final boolean deltaCapable;
    private final byte[] overrideBytes;

    public PreparedWorldFile(Path sourcePath, String relativePath, String hash, long size, long compressedSize, String contentType, boolean deltaCapable, byte[] overrideBytes) {
        this.sourcePath = sourcePath;
        this.relativePath = relativePath;
        this.hash = hash;
        this.size = size;
        this.compressedSize = compressedSize;
        this.contentType = contentType;
        this.deltaCapable = deltaCapable;
        this.overrideBytes = overrideBytes;
    }

    public Path sourcePath() {
        return this.sourcePath;
    }

    public String relativePath() {
        return this.relativePath;
    }

    public String hash() {
        return this.hash;
    }

    public long size() {
        return this.size;
    }

    public long compressedSize() {
        return this.compressedSize;
    }

    public String contentType() {
        return this.contentType;
    }

    public boolean deltaCapable() {
        return this.deltaCapable;
    }

    public byte[] overrideBytes() {
        return this.overrideBytes;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        PreparedWorldFile other = (PreparedWorldFile) o;
        return java.util.Objects.equals(this.sourcePath, other.sourcePath) && java.util.Objects.equals(this.relativePath, other.relativePath) && java.util.Objects.equals(this.hash, other.hash) && this.size == other.size && this.compressedSize == other.compressedSize && java.util.Objects.equals(this.contentType, other.contentType) && this.deltaCapable == other.deltaCapable && java.util.Objects.equals(this.overrideBytes, other.overrideBytes);
    }

    @Override
    public int hashCode() {
        return java.util.Objects.hash(this.sourcePath, this.relativePath, this.hash, this.size, this.compressedSize, this.contentType, this.deltaCapable, this.overrideBytes);
    }

    @Override
    public String toString() {
        return "PreparedWorldFile[" + "sourcePath=" + this.sourcePath + ", " + "relativePath=" + this.relativePath + ", " + "hash=" + this.hash + ", " + "size=" + this.size + ", " + "compressedSize=" + this.compressedSize + ", " + "contentType=" + this.contentType + ", " + "deltaCapable=" + this.deltaCapable + ", " + "overrideBytes=" + this.overrideBytes + "]";
    }

    public LocalFileDescriptorDto toDescriptor() {
        return new LocalFileDescriptorDto(this.relativePath, this.hash, this.size, this.compressedSize, this.contentType, this.deltaCapable);
    }
}
