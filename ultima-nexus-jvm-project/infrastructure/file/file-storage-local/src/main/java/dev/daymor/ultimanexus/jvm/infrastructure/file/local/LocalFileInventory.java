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
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

/**
 * Lists, describes and removes the objects of a store rooted at a local directory.
 *
 * <p>
 * The inventory half of {@link LocalFileStorage}, kept apart so the reactive local backend shares it. It is
 * deliberately stricter than the storage path it sits beside, because removing is its job: a bucket or a key that
 * would leave the root (or the bucket) names nothing, and no symbolic link is ever followed, whether it is the
 * bucket directory, a directory inside it or the file itself. A link is neither listed, described nor removed
 * through, so a link planted in the store cannot make a reconciliation read or delete anything outside it.
 * </p>
 *
 * {@snippet :
 *
 * LocalFileInventory inventory = new LocalFileInventory(Path.of("/srv/files"));
 *
 * try (Stream<StoredObject> objects = inventory.list("invoices")) {
 *
 *     objects.forEach(System.out::println);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileInventoryPort
 * @since  0.9.0
 */
public final class LocalFileInventory implements FileInventoryPort {

    /** The store's root, absolute and normalised. */
    private final Path root;

    /**
     * Creates the inventory of a store.
     *
     * @param root the store's root directory.
     */
    public LocalFileInventory(final Path root) {

        this.root = Objects.requireNonNull(root, "root").toAbsolutePath().normalize();
    }

    @Override
    public Stream<StoredObject> list(final String bucket) {

        final Optional<Path> directory = bucketDirectory(bucket);

        if (directory.isEmpty()) {

            return Stream.empty();
        }

        try {

            return Files.walk(directory.get()).flatMap(path -> describe(directory.get(), path).stream());
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to list bucket '" + bucket + "'", exception);
        }
    }

    @Override
    public Optional<StoredObject> stat(final String bucket, final String key) {

        return bucketDirectory(bucket).flatMap(directory -> inside(directory, key))
            .flatMap(file -> describe(bucketDirectory(bucket).orElseThrow(), file));
    }

    @Override
    public void remove(final String bucket, final String key) {

        final Optional<Path> file = bucketDirectory(bucket).flatMap(directory -> inside(directory, key));

        if (file.isEmpty()) {

            return;
        }

        try {

            Files.deleteIfExists(file.get());
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to remove object (bucket '" + bucket + "', key '" + key + "')",
                exception);
        }
    }

    // The bucket directory, only when it is a real directory directly under the root: a name that climbs, is
    // empty or is a link names nothing.
    private Optional<Path> bucketDirectory(final String bucket) {

        final Path directory = root.resolve(Objects.requireNonNull(bucket, "bucket")).normalize();

        if (directory.equals(root)
            || !directory.startsWith(root)
            || !Files.isDirectory(directory, LinkOption.NOFOLLOW_LINKS)) {

            return Optional.empty();
        }
        return Optional.of(directory);
    }

    // The file a key names inside the bucket, only when no part of the path is a link and it stays inside.
    private static Optional<Path> inside(final Path directory, final String key) {

        final Path file = directory.resolve(Objects.requireNonNull(key, "key")).normalize();

        if (file.equals(directory) || !file.startsWith(directory)) {

            return Optional.empty();
        }
        Path step = directory;

        for (final Path part: directory.relativize(file)) {

            step = step.resolve(part);

            if (Files.isSymbolicLink(step)) {

                return Optional.empty();
            }
        }
        return Optional.of(file);
    }

    // A regular file as a stored object; anything else (a directory, a link, a file gone since it was listed) is not.
    private static Optional<StoredObject> describe(final Path directory, final Path file) {

        try {

            final BasicFileAttributes attributes
                = Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);

            if (!attributes.isRegularFile()) {

                return Optional.empty();
            }
            return Optional.of(
                new StoredObject(key(directory, file), attributes.size(), attributes.lastModifiedTime().toInstant()));
        } catch (final NoSuchFileException gone) {

            return Optional.empty();
        } catch (final IOException exception) {

            throw new UncheckedIOException("Failed to read " + file, exception);
        }
    }

    private static String key(final Path directory, final Path file) {

        final StringBuilder key = new StringBuilder();

        for (final Path part: directory.relativize(file)) {

            if (!key.isEmpty()) {

                key.append('/');
            }
            key.append(part);
        }
        return key.toString();
    }
}
