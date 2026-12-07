package pluginsfix.iceresourcepack.domain;

import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

public record PackSnapshot(
        UUID id,
        String fileName,
        byte[] sha1Bytes,
        String sha1Hex,
        byte[] content
) {
    public PackSnapshot {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(fileName, "fileName must not be null");
        Objects.requireNonNull(sha1Bytes, "sha1Bytes must not be null");
        Objects.requireNonNull(sha1Hex, "sha1Hex must not be null");
        Objects.requireNonNull(content, "content must not be null");
        sha1Bytes = Arrays.copyOf(sha1Bytes, sha1Bytes.length);
        content = Arrays.copyOf(content, content.length);
    }

    @Override
    public byte[] sha1Bytes() {
        return Arrays.copyOf(sha1Bytes, sha1Bytes.length);
    }

    @Override
    public byte[] content() {
        return Arrays.copyOf(content, content.length);
    }

    public long sizeBytes() {
        return content.length;
    }

    public long sizeKilobytes() {
        return Math.max(1L, content.length / 1024L);
    }

    public void writeTo(java.io.OutputStream output) throws java.io.IOException {
        output.write(content);
    }
}
