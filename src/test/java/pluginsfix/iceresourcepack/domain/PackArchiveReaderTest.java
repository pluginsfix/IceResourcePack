package pluginsfix.iceresourcepack.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

final class PackArchiveReaderTest {
    @TempDir
    Path tempDir;

    @Test
    void returnsEmptyWhenPackFileDoesNotExist() throws IOException {
        Optional<PackSnapshot> result = PackArchiveReader.read(tempDir, "missing.zip");
        assertThat(result).isEmpty();
    }

    @Test
    void computesDeterministicSha1AndUuidForExistingArchive() throws IOException {
        byte[] bytes = "mock-zip-content".getBytes(StandardCharsets.UTF_8);
        Files.write(tempDir.resolve("pack.zip"), bytes);

        Optional<PackSnapshot> first = PackArchiveReader.read(tempDir, "pack.zip");
        Optional<PackSnapshot> second = PackArchiveReader.read(tempDir, "pack.zip");

        assertThat(first).isPresent();
        assertThat(second).isPresent();
        assertThat(first.get().sha1Bytes()).hasSize(20);
        assertThat(first.get().sha1Hex()).hasSize(40);
        assertThat(first.get().id()).isEqualTo(second.get().id());
        assertThat(first.get().content()).isEqualTo(bytes);
    }

    @Test
    void rejectsPathTraversalInFileName() {
        assertThatThrownBy(() -> PackArchiveReader.resolvePackPath(tempDir, "../secret.zip"))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> PackArchiveReader.resolvePackPath(tempDir, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
