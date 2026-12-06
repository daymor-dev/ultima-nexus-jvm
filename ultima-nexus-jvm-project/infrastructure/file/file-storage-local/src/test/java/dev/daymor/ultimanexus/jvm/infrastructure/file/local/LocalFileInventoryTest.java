/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.file.local;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Unit tests for {@link LocalFileInventory}: it lists regular files only, never leaves its bucket, never follows a
 * symbolic link and removes only what lies inside the bucket.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LocalFileInventoryTest {

    /** The bucket the tests use. */
    private static final String BUCKET = "tracks";

    /** A key inside a sub-directory. */
    private static final String NESTED = "2026/10/a.mp3";

    /** The content of {@link #NESTED}. */
    private static final String NESTED_CONTENT = "abc";

    /** A key at the top of the bucket. */
    private static final String TOP = "top.bin";

    /** The content of {@link #TOP}. */
    private static final String TOP_CONTENT = "12345";

    /** A file outside the store that nothing may touch. */
    private static final String SECRET_FILE = "secret.txt";

    /** What {@link #SECRET_FILE} holds. */
    private static final String SECRET = "secret";

    /** A real file of the bucket. */
    private static final String REAL = "real.bin";

    /** The name of a symbolic link. */
    private static final String LINKED = "linked";

    /** The name of a symbolic link inside the bucket. */
    private static final String LINK = "link";

    /** The name of another bucket. */
    private static final String OTHER = "other";

    /** A file name used by several tests. */
    private static final String X_BIN = "x.bin";

    /** The file kept by the removal test. */
    private static final String KEEP = "keep.bin";

    /** The file removed by the removal test. */
    private static final String DROP = "drop.bin";

    /** The seconds a listing's dates may lie in the future. */
    private static final long CLOCK_SLACK = 5L;

    /** The store's root, per test. */
    @TempDir
    private Path root;

    /** A directory beside the store that nothing may touch. */
    @TempDir
    private Path outside;

    /** The inventory under test. */
    private LocalFileInventory inventory;

    @BeforeEach
    void setUp() {

        inventory = new LocalFileInventory(root);
    }

    @Test
    void listsEveryRegularFileWithItsSizeAndDate() throws IOException {

        write(BUCKET, TOP, TOP_CONTENT);
        write(BUCKET, NESTED, NESTED_CONTENT);

        try (Stream<StoredObject> objects = inventory.list(BUCKET)) {

            final List<StoredObject> listed = objects.sorted((a, b) -> a.key().compareTo(b.key())).toList();

            assertThat(listed).extracting(StoredObject::key).containsExactly(NESTED, TOP);
            assertThat(listed).extracting(StoredObject::size)
                .containsExactly((long) NESTED_CONTENT.length(), (long) TOP_CONTENT.length());
            assertThat(listed.get(0).lastModified()).isBefore(Instant.now().plusSeconds(CLOCK_SLACK));
        }
    }

    @Test
    void unknownBucketsListNothing() {

        try (Stream<StoredObject> objects = inventory.list("never-created")) {

            assertThat(objects).isEmpty();
        }
    }

    @Test
    void bucketNamesThatClimbOutOfTheRootListNothing() throws IOException {

        Files.writeString(outside.resolve(SECRET_FILE), "x");

        try (Stream<StoredObject> objects = inventory.list("../" + outside.getFileName())) {

            assertThat(objects).isEmpty();
        }
    }

    @Test
    void symbolicLinksToFilesAndDirectoriesAreNeverListedNorFollowed() throws IOException {

        write(BUCKET, REAL, "x");
        Files.writeString(outside.resolve(SECRET_FILE), SECRET);
        Files.createDirectories(outside.resolve("dir"));
        Files.writeString(outside.resolve("dir/deep.txt"), "deep");
        Files.createSymbolicLink(root.resolve(BUCKET).resolve("link-file"), outside.resolve(SECRET_FILE));
        Files.createSymbolicLink(root.resolve(BUCKET).resolve("link-dir"), outside.resolve("dir"));

        try (Stream<StoredObject> objects = inventory.list(BUCKET)) {

            assertThat(objects).extracting(StoredObject::key).containsExactly(REAL);
        }
    }

    @Test
    void bucketsThatAreSymbolicLinksAreNotFollowed() throws IOException {

        Files.writeString(outside.resolve(SECRET_FILE), SECRET);
        Files.createSymbolicLink(root.resolve(LINKED), outside);

        try (Stream<StoredObject> objects = inventory.list(LINKED)) {

            assertThat(objects).isEmpty();
        }
    }

    @Test
    void statDescribesExistingObjectsAndNothingElse() throws IOException {

        write(BUCKET, NESTED, NESTED_CONTENT);
        Files.writeString(outside.resolve(SECRET_FILE), SECRET);
        Files.createSymbolicLink(root.resolve(BUCKET).resolve(LINK), outside.resolve(SECRET_FILE));

        assertThat(inventory.stat(BUCKET, NESTED)).hasValueSatisfying(object -> {

            assertThat(object.key()).isEqualTo(NESTED);
            assertThat(object.size()).isEqualTo(NESTED_CONTENT.length());
        });
        assertThat(inventory.stat(BUCKET, "missing")).isEmpty();
        assertThat(inventory.stat(BUCKET, LINK)).isEmpty();
        assertThat(inventory.stat(BUCKET, climbingToSecret())).isEmpty();
        assertThat(inventory.stat(BUCKET, "2026")).isEmpty();
    }

    @Test
    void removeDeletesExactlyTheNamedObject() throws IOException {

        write(BUCKET, KEEP, "k");
        write(BUCKET, DROP, "d");

        inventory.remove(BUCKET, DROP);

        assertThat(root.resolve(BUCKET).resolve(DROP)).doesNotExist();
        assertThat(root.resolve(BUCKET).resolve(KEEP)).exists();
    }

    @Test
    void removingAbsentObjectsChangesNothing() {

        assertThatCode(() -> inventory.remove(BUCKET, "never.bin")).doesNotThrowAnyException();
    }

    @Test
    void removeRefusesKeysThatClimbOutOfTheBucketAndLeavesTheFileAlone() throws IOException {

        final Path secret = outside.resolve(SECRET_FILE);
        Files.writeString(secret, SECRET);
        write(OTHER, X_BIN, "x");
        write(BUCKET, "y.bin", "y");

        inventory.remove(BUCKET, climbingToSecret());
        inventory.remove(BUCKET, "../" + OTHER + "/" + X_BIN);

        assertThat(secret).exists();
        assertThat(root.resolve(OTHER).resolve(X_BIN)).exists();
    }

    @Test
    void removeNeverDeletesThroughSymbolicLinkedDirectories() throws IOException {

        final Path secret = outside.resolve(SECRET_FILE);
        Files.writeString(secret, SECRET);
        Files.createDirectories(root.resolve(BUCKET));
        Files.createSymbolicLink(root.resolve(BUCKET).resolve(LINKED), outside);

        inventory.remove(BUCKET, LINKED + "/" + SECRET_FILE);

        assertThat(secret).exists();
    }

    // A key that climbs out of the bucket and the root to the file beside the store.
    private String climbingToSecret() {

        return "../../" + outside.getFileName() + "/" + SECRET_FILE;
    }

    private void write(final String bucket, final String key, final String content) throws IOException {

        final Path file = root.resolve(bucket).resolve(key);

        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
