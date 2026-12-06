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

package dev.daymor.ultimanexus.jvm.processor.common.kmp;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * Where a build wants generated Kotlin Multiplatform sources written.
 *
 * <p>
 * Kotlin Multiplatform output is the one generated artefact that does not
 * belong to the compilation producing it. Every other generator emits Java
 * that the same {@code javac} (or the same Kotlin compilation) goes on to
 * compile, so writing through the filer is correct. Multiplatform sources
 * are compiled by a different toolchain for Android, iOS and desktop
 * targets, so they must land in a directory another module compiles
 * instead — the filer cannot express that, and a Kotlin file placed in the
 * current compilation's output would be handed to a compiler that cannot
 * read it.
 * </p>
 *
 * <p>
 * A build therefore names the destination with the
 * {@code ultimanexus.kmp.output} compiler argument, an absolute path to
 * the directory the multiplatform module compiles as part of its shared
 * source set (conventionally a generated directory under the application's
 * build directory, never a committed source tree). When the option is absent the
 * channel is inactive and nothing is written, so an application that has
 * not opted in still compiles.
 * </p>
 *
 * <p>
 * A file the user is meant to own — a scaffold, written once and then left
 * alone — cannot live in that generated directory, where nobody edits and a
 * clean build deletes it. The {@code ultimanexus.kmp.scaffold} compiler
 * argument names the multiplatform module's own source root for those
 * instead; without it they fall back to the generated directory, where they
 * still compile but stay the generator's.
 * </p>
 *
 * {@snippet :
 * KmpOutput output = KmpOutput.forOptions(processingEnv.getOptions());
 *
 * if (output.isActive()) {
 *
 *     output.write("com.example.client", "CompanyClient.kt", renderedSource);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    KmpOutputWriter
 * @since  0.9.0
 */
public final class KmpOutput {

    /** The compiler argument naming the multiplatform source root. */
    public static final String OPTION = "ultimanexus.kmp.output";

    /** The compiler argument naming the source root user-owned scaffolds are written into once. */
    public static final String SCAFFOLD_OPTION = "ultimanexus.kmp.scaffold";

    /** The name of the shared source set directory. */
    private static final String COMMON_MAIN = "commonMain";

    /** The directory name every Kotlin source root ends in. */
    private static final String KOTLIN_DIRECTORY = "kotlin";

    /** The extension of the files whose imports are organized on the way out. */
    private static final String KOTLIN_EXTENSION = ".kt";

    /** The destination root, or {@code null} when the build did not opt in. */
    private final @Nullable Path sourceRoot;

    /** Where scaffolds go: the named scaffold root, else the destination root. */
    private final @Nullable Path scaffoldRoot;

    /** The sink the rendered sources are handed to. */
    private final KmpOutputWriter writer;

    private KmpOutput(final @Nullable Path root, final @Nullable Path scaffolds, final KmpOutputWriter writer) {

        this.sourceRoot = root;
        this.scaffoldRoot = scaffoldRootOf(root, scaffolds);
        this.writer = writer;
    }

    private static @Nullable Path scaffoldRootOf(final @Nullable Path root, final @Nullable Path scaffolds) {

        if (scaffolds == null) {

            return root;
        }

        return scaffolds;
    }

    /**
     * Reads the destination from the compiler arguments.
     *
     * @param  options the annotation-processing options.
     * @return         the channel, inactive when the option is absent or
     *                 blank.
     */
    public static KmpOutput forOptions(final Map<String, String> options) {

        return forOptions(options, KmpOutputWriter.toFileSystem());
    }

    /**
     * Reads the destination from the compiler arguments, writing through
     * the supplied sink.
     *
     * <p>
     * The sink is the seam a test substitutes to assert what would be
     * written without touching the file system.
     * </p>
     *
     * @param  options the annotation-processing options.
     * @param  writer  the sink rendered sources are handed to.
     * @return         the channel, inactive when the option is absent or
     *                 blank.
     */
    public static KmpOutput forOptions(final Map<String, String> options, final KmpOutputWriter writer) {

        final Path root = pathOption(options, OPTION);

        if (root == null) {

            return new KmpOutput(null, null, writer);
        }

        return new KmpOutput(root, pathOption(options, SCAFFOLD_OPTION), writer);
    }

    private static @Nullable Path pathOption(final Map<String, String> options, final String option) {

        final String raw = options.get(option);

        if (raw == null || raw.isBlank()) {

            return null;
        }

        return Path.of(raw.trim());
    }

    /**
     * Whether the build opted in to multiplatform emission.
     *
     * @return {@code true} when a destination was named.
     */
    public boolean isActive() {

        return sourceRoot != null;
    }

    /**
     * The destination root, when the build named one.
     *
     * @return the multiplatform source root, or empty when inactive.
     */
    public Optional<Path> root() {

        return Optional.ofNullable(sourceRoot);
    }

    /**
     * Writes one rendered multiplatform source file.
     *
     * <p>
     * The package name becomes the directory path under the root, matching
     * the layout every Kotlin build expects. Writing while inactive is a
     * no-op rather than an error, so a generator may call this
     * unconditionally.
     * </p>
     *
     * @param  packageName the generated file's package.
     * @param  fileName    the file name, including its extension.
     * @param  source      the rendered source text.
     * @return             the path written, or empty when inactive.
     */
    public Optional<Path> write(final String packageName, final String fileName, final String source) {

        final Path target = resolve(sourceRoot, packageName, fileName);

        if (target == null) {

            return Optional.empty();
        }
        writer.write(target, organized(fileName, source));

        return Optional.of(target);
    }

    /**
     * Writes one multiplatform source file the user is meant to own, creating
     * it only the first time.
     *
     * <p>
     * A generated file that a user is invited to change cannot be rewritten on
     * every build, or the change is lost the next time anything triggers
     * regeneration. Scaffolding it once and then leaving it alone is what makes
     * the invitation real: the file starts as working generated code and
     * becomes the user's the moment they touch it.
     * </p>
     *
     * @param  packageName the generated file's package.
     * @param  fileName    the file name, including its extension.
     * @param  source      the rendered source text.
     * @return             the path created, or empty when inactive or when a
     *                     file was already there.
     */
    public Optional<Path> writeOnce(final String packageName, final String fileName, final String source) {

        final Path target = resolve(scaffoldRoot, packageName, fileName);

        if (target == null || !writer.writeIfAbsent(target, organized(fileName, source))) {

            return Optional.empty();
        }

        return Optional.of(target);
    }

    /**
     * Writes one source file the user is meant to own into another source set of the same multiplatform module, once.
     *
     * <p>
     * The scaffold root names the module's {@code src/commonMain/kotlin}; a platform entry point belongs to a
     * sibling such as {@code src/jvmMain/kotlin}. The sibling is derived from the scaffold root and only when that
     * root has exactly this shape, so a build that points the scaffold elsewhere gets no file in a place nobody named.
     * </p>
     *
     * {@snippet :
     *
     * output.writeOnceInSourceSet("jvmMain", new KmpOutput.Scaffold("com.example", "DesktopApp.kt", source));
     * }
     *
     * @param  sourceSet the sibling source set, such as {@code jvmMain}; a plain identifier.
     * @param  file      the file to write.
     * @return           the path created, or empty when inactive, when the scaffold root is not a
     *                   {@code commonMain/kotlin} directory, or when a file was already there.
     */
    public Optional<Path> writeOnceInSourceSet(final String sourceSet, final Scaffold file) {

        if (!sourceSet.matches("[A-Za-z][A-Za-z0-9]*")) {

            throw new IllegalArgumentException("Not a source set name: " + sourceSet);
        }
        final Path root = sourceSetRoot(sourceSet);

        if (root == null) {

            return Optional.empty();
        }

        return writeOnceAt(root, file);
    }

    /**
     * The root of a sibling source set of the scaffold root, when the scaffold root is a module's
     * {@code src/commonMain/kotlin}.
     *
     * @param  sourceSet the sibling source set, such as {@code jvmMain}.
     * @return           the sibling's Kotlin root, or {@code null} when there is no such shape.
     */
    public @Nullable Path sourceSetRoot(final String sourceSet) {

        final Path language = fileName(scaffoldRoot);
        final Path common = parentOf(scaffoldRoot);
        final Path module = parentOf(common);

        if (language == null
            || common == null
            || module == null
            || !KOTLIN_DIRECTORY.equals(language.toString())
            || !COMMON_MAIN.equals(String.valueOf(fileName(common)))) {

            return null;
        }

        return module.resolve(sourceSet).resolve(KOTLIN_DIRECTORY);
    }

    private static @Nullable Path fileName(final @Nullable Path path) {

        if (path == null) {

            return null;
        }
        return path.getFileName();
    }

    private static @Nullable Path parentOf(final @Nullable Path path) {

        if (path == null) {

            return null;
        }
        return path.getParent();
    }

    /**
     * Writes one source file the user is meant to own under an explicitly named root, once.
     *
     * @param  root the absolute source root, such as an Android application module's {@code src/main/kotlin}.
     * @param  file the file to write.
     * @return      the path created, or empty when a file was already there.
     */
    public Optional<Path> writeOnceAt(final Path root, final Scaffold file) {

        final Path target = resolve(root, file.packageName(), file.fileName());

        if (target == null || !writer.writeIfAbsent(target, organized(file.fileName(), file.source()))) {

            return Optional.empty();
        }

        return Optional.of(target);
    }

    /**
     * Reads a source file this output previously scaffolded, when it is still there.
     *
     * <p>
     * The counterpart of {@link #writeOnce}: a file written once is never rewritten, so the only
     * way to know whether it has kept pace with what the generators now emit is to read it back.
     * </p>
     *
     * {@snippet :
     *
     * if (output.writeOnce(packageName, fileName, scaffold).isEmpty()) {
     *
     *     output.read(packageName, fileName).ifPresent(existing -> compareWith(scaffold, existing));
     * }
     * }
     *
     * @param  packageName the package the file sits in.
     * @param  fileName    the file's name.
     * @return             its content, or empty when there is no such file or it cannot be read.
     */
    public Optional<String> read(final String packageName, final String fileName) {

        final Path target = resolve(scaffoldRoot, packageName, fileName);

        if (target == null || !Files.isReadable(target)) {

            return Optional.empty();
        }

        try {

            return Optional.of(Files.readString(target, StandardCharsets.UTF_8));
        } catch (final IOException e) {

            // Unreadable is not a failure worth stopping a build for: the caller only wants to
            // compare against it, and comparing against nothing is the same as finding no drift.
            return Optional.empty();
        }
    }

    /**
     * Imports the qualified type names a Kotlin source spells out, so every generated file reads
     * like a hand-written one whichever generator rendered it.
     *
     * @param  fileName the file name, whose extension says whether the source is Kotlin.
     * @param  source   the rendered source.
     * @return          the source with its imports organized, or unchanged when it is not Kotlin.
     */
    private static String organized(final String fileName, final String source) {

        if (!fileName.endsWith(KOTLIN_EXTENSION)) {

            return source;
        }

        return KotlinImportOrganizer.organize(source);
    }

    private static @Nullable Path resolve(final @Nullable Path root, final String packageName, final String fileName) {

        if (root == null) {

            return null;
        }
        Path directory = root;

        for (final String segment: packageName.split("\\.")) {

            if (!segment.isEmpty()) {

                directory = directory.resolve(segment);
            }
        }

        return directory.resolve(fileName);
    }

    /**
     * A source file the user is meant to own.
     *
     * @param packageName the file's package.
     * @param fileName    the file name, including its extension.
     * @param source      the rendered source text.
     */
    public record Scaffold(String packageName, String fileName, String source) {}
}
