package pluginsfix.iceresourcepack.domain;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

public final class PackArchiveReader {
    private PackArchiveReader() {
    }

    public static Path resolvePackPath(Path baseDirectory, String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("pack.file-name must not be blank");
        }
        Path normalizedBase = baseDirectory.toAbsolutePath().normalize();
        Path resolved = normalizedBase.resolve(fileName).normalize();
        if (!resolved.startsWith(normalizedBase)) {
            throw new SecurityException("Path traversal detected in pack.file-name: " + fileName);
        }
        return resolved;
    }

    public static Optional<PackSnapshot> read(Path baseDirectory, String fileName) throws IOException {
        Path packPath = resolvePackPath(baseDirectory, fileName);
        if (!Files.isRegularFile(packPath)) {
            return Optional.empty();
        }
        byte[] content = Files.readAllBytes(packPath);
        byte[] sha1Bytes = sha1(content);
        String sha1Hex = HexFormat.of().formatHex(sha1Bytes);
        UUID packId = UUID.nameUUIDFromBytes(sha1Bytes);
        return Optional.of(new PackSnapshot(packId, packPath.getFileName().toString(), sha1Bytes, sha1Hex, content));
    }

    private static byte[] sha1(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            return digest.digest(content);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 algorithm unavailable", e);
        }
    }
}
