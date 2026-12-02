package link.sharedworld.api;

import java.io.IOException;
import java.io.InputStream;

/**
 * Harness-only stand-in for the real SharedWorldApiClient (which drags in
 * Minecraft classes). Contains verbatim copies of the two nested types that
 * ResumableBlobUploader and the download path use.
 */
public final class SharedWorldApiClient {
    private SharedWorldApiClient() {
    }

    @FunctionalInterface
    public interface UploadProgressListener {
        void onBytesTransferred(long bytesTransferred, long totalBytes);
    }

    static final class ProgressInputStream extends InputStream {
        private final InputStream delegate;
        private final long totalBytes;
        private final UploadProgressListener listener;
        private long transferredBytes;

        ProgressInputStream(InputStream delegate, long totalBytes, UploadProgressListener listener) {
            this.delegate = delegate;
            this.totalBytes = totalBytes;
            this.listener = listener;
            this.listener.onBytesTransferred(0L, totalBytes);
        }

        @Override
        public int read() throws IOException {
            int read = this.delegate.read();
            if (read >= 0) {
                this.reportProgress(1L);
            }
            return read;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int read = this.delegate.read(b, off, len);
            if (read > 0) {
                this.reportProgress(read);
            }
            return read;
        }

        @Override
        public void close() throws IOException {
            this.delegate.close();
        }

        private void reportProgress(long delta) {
            this.transferredBytes = Math.min(this.totalBytes, this.transferredBytes + delta);
            this.listener.onBytesTransferred(this.transferredBytes, this.totalBytes);
        }
    }
}
