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

import java.io.File;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.processing.Processor;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

/**
 * Runs annotation processors over test sources with the system Java compiler,
 * the way a build would, against the test's own classpath.
 *
 * <p>
 * Each call returns a new, immutable compilation, so a test class can keep
 * one configured compilation in a constant and add a per-test option where it
 * needs one. By default only annotation processing runs ({@code -proc:only})
 * and the source directory is on the source path, so a processor can resolve
 * sibling declarations it was not handed.
 * </p>
 *
 * {@snippet :
 *
 * CompilationResult result = ProcessorCompilation.of(StackProcessor.class)
 *     .withOption("ultimanexus.kmp.output", kmpRoot.toString())
 *     .compileAll(paths);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ProcessorCompilation {

    /** The processors named on the command line; empty to discover them from the classpath. */
    private final List<String> processors;

    /** The extra compiler options, in order. */
    private final List<String> options;

    /** Whether the source directory is on the source path. */
    private final boolean sourcePath;

    /** Whether only annotation processing runs. */
    private final boolean processingOnly;

    private ProcessorCompilation(
        final List<String> processors, final List<String> options, final boolean sourcePath,
        final boolean processingOnly) {

        this.processors = List.copyOf(processors);
        this.options = List.copyOf(options);
        this.sourcePath = sourcePath;
        this.processingOnly = processingOnly;
    }

    /**
     * Creates a compilation running exactly the given processors.
     *
     * @param  processors The processors to run, in order.
     * @return            The compilation.
     */
    @SafeVarargs
    public static ProcessorCompilation of(final Class<? extends Processor>... processors) {

        final List<String> names = new ArrayList<>();

        for (final Class<? extends Processor> processor: processors) {

            names.add(processor.getName());
        }
        return new ProcessorCompilation(names, List.of(), true, true);
    }

    /**
     * Creates a compilation running exactly the processors named.
     *
     * @param  processorNames The processors' fully qualified names, in order.
     * @return                The compilation.
     */
    public static ProcessorCompilation named(final String... processorNames) {

        return new ProcessorCompilation(List.of(processorNames), List.of(), true, true);
    }

    /**
     * Creates a compilation running every processor the classpath registers,
     * as a build with no explicit processor list does.
     *
     * @return The compilation.
     */
    public static ProcessorCompilation discovered() {

        return new ProcessorCompilation(List.of(), List.of(), true, true);
    }

    /**
     * Passes a processor option, as {@code -Akey=value} does.
     *
     * @param  key   The option's name.
     * @param  value The option's value.
     * @return       A compilation passing the option too.
     */
    public ProcessorCompilation withOption(final String key, final String value) {

        final List<String> extended = new ArrayList<>(options);
        extended.add("-A" + key + "=" + value);
        return new ProcessorCompilation(processors, extended, sourcePath, processingOnly);
    }

    /**
     * Leaves the source directory off the source path, so the processors see
     * only the sources they are handed.
     *
     * @return A compilation without a source path.
     */
    public ProcessorCompilation withoutSourcePath() {

        return new ProcessorCompilation(processors, options, false, processingOnly);
    }

    /**
     * Compiles the sources to classes after processing them, instead of only
     * processing them.
     *
     * @return A compilation that also compiles.
     */
    public ProcessorCompilation withClassOutput() {

        return new ProcessorCompilation(processors, options, sourcePath, false);
    }

    /**
     * Compiles the given sources.
     *
     * @param  paths       Where the compilation works.
     * @param  sources     The sources to compile.
     * @return             What the compilation produced.
     * @throws IOException When the compiler's file manager cannot be set up.
     */
    public CompilationResult compile(final CompilationPaths paths, final Path... sources) throws IOException {

        return compile(paths, List.of(sources));
    }

    /**
     * Compiles the given sources.
     *
     * @param  paths       Where the compilation works.
     * @param  sources     The sources to compile.
     * @return             What the compilation produced.
     * @throws IOException When the compiler's file manager cannot be set up.
     */
    public CompilationResult compile(final CompilationPaths paths, final List<Path> sources) throws IOException {

        final JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();

        try (StandardJavaFileManager fileManager = javac.getStandardFileManager(diagnostics, null, null)) {

            if (sourcePath) {

                fileManager.setLocationFromPaths(StandardLocation.SOURCE_PATH, List.of(paths.sourceDir()));
            }
            fileManager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(paths.outputDir()));
            fileManager.setLocationFromPaths(StandardLocation.SOURCE_OUTPUT, List.of(paths.generatedDir()));
            fileManager.setLocationFromPaths(StandardLocation.CLASS_PATH, testClasspath());

            final StringWriter output = new StringWriter();
            final Boolean succeeded
                = javac
                    .getTask(output, fileManager, diagnostics, arguments(), null,
                        fileManager.getJavaFileObjectsFromPaths(sources))
                    .call();

            return new CompilationResult(Boolean.TRUE.equals(succeeded), diagnostics.getDiagnostics(),
                output.toString());
        }
    }

    /**
     * Compiles every Java source below the source directory.
     *
     * @param  paths       Where the compilation works.
     * @return             What the compilation produced.
     * @throws IOException When the sources cannot be listed or the compiler's
     *                     file manager cannot be set up.
     */
    public CompilationResult compileAll(final CompilationPaths paths) throws IOException {

        try (Stream<Path> files = Files.walk(paths.sourceDir())) {

            return compile(paths, files.filter(file -> file.toString().endsWith(".java")).sorted().toList());
        }
    }

    private List<String> arguments() {

        final List<String> arguments = new ArrayList<>();

        if (!processors.isEmpty()) {

            arguments.add("-processor");
            arguments.add(String.join(",", processors));
        }

        if (processingOnly) {

            arguments.add("-proc:only");
        }
        arguments.addAll(options);
        return Collections.unmodifiableList(arguments);
    }

    private static List<Path> testClasspath() {

        return Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator))
            .filter(entry -> !entry.isEmpty())
            .map(Path::of)
            .toList();
    }
}
