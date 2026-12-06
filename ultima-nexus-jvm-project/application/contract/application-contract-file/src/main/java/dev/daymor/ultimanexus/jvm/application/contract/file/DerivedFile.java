/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;

/**
 * One file a {@link FileDerivation} computed from an upload, with the small facts it learnt on the way.
 *
 * <p>
 * The {@link #name()} is both the recorded filename and the variant the file is read by, at
 * {@code GET …/{id}/<attachment>/variants/{name}}: a screen asks for {@code small.webp} without
 * learning a file id first. Names are therefore unique within one derivation, and a name carrying the
 * format's extension downloads under a sensible name as well.
 * </p>
 *
 * <p>
 * <strong>Where the content lives.</strong> A small result is held in memory ({@link #DerivedFile(String, String,
 * byte[])}). A large one — an encoded track — lives in a file the derivation wrote ({@link #ofFile}), and is
 * streamed from there to the store without ever being read whole: {@link #asUpload()} opens it lazily. The
 * file is the derivation's to create and the framework's to delete: whoever receives a derived file calls
 * {@link #release()} once it is stored or abandoned, and {@link DerivedFiles#releaseAll} does it for a whole result, so
 * no
 * temporary file outlives the work, however it ended.
 * </p>
 *
 * <p>
 * <strong>Metadata.</strong> A derivation may attach a few facts it found while working — the playing time of
 * the audio, its codec — which reach the application with the stored file (see {@link DerivedFilesStored}).
 * They are bounded, so a derivation cannot turn them into a channel for bulk data: at most
 * {@value #MAX_METADATA_ENTRIES} entries, a key of letters, digits, dots, hyphens and underscores up to
 * {@value #MAX_METADATA_KEY_LENGTH} characters, and a value of at most {@value #MAX_METADATA_VALUE_LENGTH}
 * characters without control characters.
 * </p>
 *
 * {@snippet :
 *
 * DerivedFile small = new DerivedFile("small.webp", "image/webp", webpBytes);
 *
 * DerivedFile track = DerivedFile.ofFile("stream.m4a", "audio/mp4", encoded, Map.of("durationSeconds", "212.4"),
 *     () -> Files.deleteIfExists(encoded));
 * }
 *
 * @author Malcolm Rozé
 * @see    FileDerivation
 * @see    DerivedFilesStored
 * @since  0.9.0
 */
public final class DerivedFile {

    /** The most metadata entries a derived file carries. */
    public static final int MAX_METADATA_ENTRIES = 16;

    /** The longest metadata key. */
    public static final int MAX_METADATA_KEY_LENGTH = 64;

    /** The longest metadata value. */
    public static final int MAX_METADATA_VALUE_LENGTH = 256;

    /** The file's name and variant. */
    private final String fileName;

    /** The file's media type. */
    private final String mediaType;

    /** The content when it is held in memory, otherwise {@code null}. */
    private final byte @Nullable [] bytes;

    /** The file holding the content when it is on disk, otherwise {@code null}. */
    private final @Nullable Path path;

    /** The content length. */
    private final long length;

    /** What the derivation reported. */
    private final Map<String, String> facts;

    /** What to run once to free what holds the content, or {@code null} when nothing does. */
    private final @Nullable Release cleanup;

    /** Whether the cleanup has run. */
    private final AtomicBoolean released = new AtomicBoolean();

    /**
     * Creates a file held in memory, without metadata.
     *
     * @param name        the file's name and variant.
     * @param contentType the file's media type.
     * @param content     the file's content, copied.
     */
    public DerivedFile(final String name, final String contentType, final byte[] content) {

        this(name, contentType, content, Map.of());
    }

    /**
     * Creates a file held in memory.
     *
     * @param  name                     the file's name and variant.
     * @param  contentType              the file's media type.
     * @param  content                  the file's content, copied.
     * @param  metadata                 what the derivation found, within the bounds above.
     * @throws IllegalArgumentException when the name or the metadata is invalid.
     */
    public DerivedFile(
        final String name, final String contentType, final byte[] content, final Map<String, String> metadata) {

        this(name, contentType, Objects.requireNonNull(content, "content").clone(), null, content.length, metadata,
            null);
    }

    private DerivedFile(
        final String name, final String contentType, final byte @Nullable [] bytes, final @Nullable Path path,
        final long length, final Map<String, String> metadata, final @Nullable Release cleanup) {

        this.fileName = Objects.requireNonNull(name, "name");
        this.mediaType = Objects.requireNonNull(contentType, "contentType");

        if (name.isBlank() || name.indexOf('/') >= 0) {

            throw new IllegalArgumentException(
                "A derived file's name is the path segment it is read by, so it cannot be blank or contain '/': "
                    + name);
        }
        this.bytes = bytes;
        this.path = path;
        this.length = length;
        DerivedFileMetadata.check(metadata);
        this.facts = Map.copyOf(metadata);
        this.cleanup = cleanup;
    }

    /**
     * Creates a file that lives on disk.
     *
     * <p>
     * The content is never read into memory by the framework: it is streamed to the store from {@code file}.
     * {@code release} is run once, by {@link #release()}, and must delete {@code file} (and whatever else only
     * this result needed, such as the directory it was written in).
     * </p>
     *
     * @param  name                     the file's name and variant.
     * @param  contentType              the file's media type.
     * @param  file                     the file holding the content; it is not copied.
     * @param  metadata                 what the derivation found, within the bounds above.
     * @param  release                  frees the file; run at most once. It may throw {@link IOException}.
     * @return                          the derived file.
     * @throws IllegalArgumentException when the name or the metadata is invalid.
     * @throws UncheckedIOException     when the file's length cannot be read.
     */
    public static DerivedFile ofFile(
        final String name, final String contentType, final Path file, final Map<String, String> metadata,
        final Release release) {

        try {

            return new DerivedFile(name, contentType, null, Objects.requireNonNull(file, "file"), Files.size(file),
                metadata, Objects.requireNonNull(release, "release"));
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to read the size of the derived file " + name, failure);
        }
    }

    /**
     * The file's name, which is also the variant it is read by.
     *
     * @return the name.
     */
    public String name() {

        return fileName;
    }

    /**
     * The file's media type.
     *
     * @return the media type.
     */
    public String contentType() {

        return mediaType;
    }

    /**
     * Reads a copy of the whole content into memory.
     *
     * <p>
     * For a small file only: the framework streams a stored derived file with {@link #asUpload()} and never calls
     * this.
     * </p>
     *
     * @return                      the file's bytes.
     * @throws UncheckedIOException when a file on disk cannot be read.
     */
    public byte[] content() {

        if (bytes != null) {

            return Arrays.copyOf(bytes, bytes.length);
        }

        try {

            return Files.readAllBytes(Objects.requireNonNull(path));
        } catch (final IOException failure) {

            throw new UncheckedIOException("Failed to read the derived file " + fileName, failure);
        }
    }

    /**
     * Returns the content length.
     *
     * @return the number of bytes.
     */
    public long size() {

        return length;
    }

    /**
     * What the derivation found while producing the file.
     *
     * @return the metadata, immutable; empty when it reported nothing.
     */
    public Map<String, String> metadata() {

        return facts;
    }

    /**
     * Returns this file as a file to store; its content is opened when it is read, never before.
     *
     * @return the file, carrying the same name, type and content.
     */
    public UploadedFile asUpload() {

        if (bytes != null) {

            return UploadedFile.ofBytes(fileName, mediaType, bytes);
        }
        final Path file = Objects.requireNonNull(path);

        return new UploadedFile(fileName, mediaType, length, () -> Files.newInputStream(file));
    }

    /**
     * Frees what holds the content: the temporary file of a file on disk. Idempotent, and a no-op for a file held
     * in memory.
     *
     * @throws UncheckedIOException when the release fails, the first time.
     */
    public void release() {

        if (cleanup != null && released.compareAndSet(false, true)) {

            try {

                cleanup.run();
            } catch (final IOException failure) {

                throw new UncheckedIOException("Failed to release the derived file " + fileName, failure);
            }
        }
    }

    /**
     * Checks that a derivation's files can each be read by their name.
     *
     * @param  files                 what one derivation returned.
     * @return                       the same files.
     * @throws IllegalStateException when two share a name, since only one of them could be read.
     */
    public static List<DerivedFile> requireDistinctNames(final List<DerivedFile> files) {

        final Set<String> seen = new HashSet<>();

        for (final DerivedFile file: files) {

            if (!seen.add(file.name())) {

                throw new IllegalStateException("A derivation returned two files named "
                    + file.name()
                    + "; each derived file is read by its name, so the second would be unreachable.");
            }
        }

        return List.copyOf(files);
    }

    @Override
    public boolean equals(final @Nullable Object other) {

        return other instanceof final DerivedFile file
            && fileName.equals(file.fileName)
            && mediaType.equals(file.mediaType)
            && length == file.length
            && facts.equals(file.facts)
            && Arrays.equals(bytes, file.bytes)
            && Objects.equals(path, file.path);
    }

    @Override
    public int hashCode() {

        return Objects.hash(fileName, mediaType, length, facts, Arrays.hashCode(bytes), path);
    }

    @Override
    public String toString() {

        return "DerivedFile[name=" + fileName + ", contentType=" + mediaType + ", size=" + length + "]";
    }

    /**
     * Frees what holds a derived file's content.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    public interface Release {

        /**
         * Frees it.
         *
         * @throws IOException when it cannot be freed.
         */
        void run() throws IOException;
    }
}
