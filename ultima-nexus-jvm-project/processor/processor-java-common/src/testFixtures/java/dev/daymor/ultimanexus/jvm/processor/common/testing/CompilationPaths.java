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

package dev.daymor.ultimanexus.jvm.processor.common.testing;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The three directories a test compilation works in: the sources it is given,
 * the classes and resources it writes, and the sources the processors generate.
 *
 * {@snippet :
 *
 * CompilationPaths paths = CompilationPaths.under(tempDir);
 * Path entity = paths.writeSource("com/example/Company.java", source);
 *
 * ProcessorCompilation.of(StackProcessor.class).compile(paths, entity);
 *
 * String controller = paths.readGenerated("com/example/CompanyController.java");
 * }
 *
 * @param  sourceDir    Where the compiled sources are written.
 * @param  outputDir    Where classes and resources are written.
 * @param  generatedDir Where the processors write generated sources.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
public record CompilationPaths(Path sourceDir, Path outputDir, Path generatedDir) {

    /**
     * Creates the three directories under a root, normally a test's temporary
     * directory.
     *
     * @param  root        The directory to create them in.
     * @return             The created directories.
     * @throws IOException When a directory cannot be created.
     */
    public static CompilationPaths under(final Path root) throws IOException {

        final CompilationPaths paths
            = new CompilationPaths(root.resolve("src"), root.resolve("out"), root.resolve("generated"));
        Files.createDirectories(paths.sourceDir());
        Files.createDirectories(paths.outputDir());
        Files.createDirectories(paths.generatedDir());
        return paths;
    }

    /**
     * Writes a source file below the source directory, creating its package
     * directories.
     *
     * @param  relativePath The file's path below the source directory, such
     *                      as {@code com/example/Company.java}.
     * @param  source       The file's content.
     * @return              The written file.
     * @throws IOException  When the file cannot be written.
     */
    public Path writeSource(final String relativePath, final String source) throws IOException {

        final Path file = sourceDir.resolve(relativePath);
        final Path directory = file.getParent();

        if (directory != null) {

            Files.createDirectories(directory);
        }
        Files.writeString(file, source, StandardCharsets.UTF_8);
        return file;
    }

    /**
     * Resolves a file below the generated-sources directory.
     *
     * @param  relativePath The file's path below that directory.
     * @return              The path, whether or not the file was generated.
     */
    public Path generated(final String relativePath) {

        return generatedDir.resolve(relativePath);
    }

    /**
     * Reads a generated source file.
     *
     * @param  relativePath The file's path below the generated-sources
     *                      directory.
     * @return              The file's content.
     * @throws IOException  When the file was not generated or cannot be read.
     */
    public String readGenerated(final String relativePath) throws IOException {

        return Files.readString(generated(relativePath), StandardCharsets.UTF_8);
    }

    /**
     * Resolves a file below the class-output directory, where resources are
     * written.
     *
     * @param  relativePath The file's path below that directory.
     * @return              The path, whether or not the file was written.
     */
    public Path output(final String relativePath) {

        return outputDir.resolve(relativePath);
    }
}
