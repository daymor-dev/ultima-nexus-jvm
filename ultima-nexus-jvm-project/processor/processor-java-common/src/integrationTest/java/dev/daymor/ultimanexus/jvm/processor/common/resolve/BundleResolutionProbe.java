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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.SourceAdapterPlanReader;
import dev.daymor.ultimanexus.jvm.processor.source.javac.JavacSourceType;

/**
 * Compiles sources with a probe processor that reports how bundles resolve.
 *
 * <p>
 * The sources can be split over two compilations — a library compiled first,
 * then the sources using it with the library's class files on the class path —
 * which is how an application consumes a bundle declared in another module.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BundleResolutionProbe {

    /** The stack trigger every probe resolves. */
    static final String STACK_TRIGGER = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The security annotation an application bundle may carry. */
    static final String SECURED = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    /** The REST exposure an application bundle may carry. */
    static final String EXPOSE_REST = "dev.daymor.ultimanexus.jvm.annotation.ExposeRest";

    /** The package every probe source declares. */
    private static final String PACKAGE_PATH = "test/model";

    /** The javac option naming the classpath both compilations read. */
    private static final String CLASSPATH_OPTION = "-classpath";

    private BundleResolutionProbe() {

        // Not instantiable
    }

    /**
     * Compiles the library sources, then the application sources against them,
     * and reports what the probe saw in the application compilation.
     *
     * @param  tempDir     the directory to compile in
     * @param  library     simple type name to source, compiled first without processing
     * @param  application simple type name to source, compiled with the probe
     * @return             what the probe resolved
     * @throws IOException when the sources cannot be written
     */
    static
        Resolution resolve(final Path tempDir, final Map<String, String> library, final Map<String, String> application)
            throws IOException {

        final Path libraryClasses = tempDir.resolve("library-classes");
        Files.createDirectories(libraryClasses);
        final String classpath = System.getProperty("java.class.path") + File.pathSeparator + libraryClasses;

        if (!library.isEmpty()) {

            compile(write(tempDir.resolve("library-src"), library), libraryClasses,
                List.of("-proc:none", CLASSPATH_OPTION, classpath), null);
        }
        final Path applicationClasses = tempDir.resolve("application-classes");
        Files.createDirectories(applicationClasses);
        final AtomicReference<Resolution> captured = new AtomicReference<>();
        compile(write(tempDir.resolve("application-src"), application), applicationClasses,
            List.of("-proc:only", CLASSPATH_OPTION, classpath), new ProbeProcessor(captured));
        return captured.get();
    }

    private static List<Path> write(final Path sourceRoot, final Map<String, String> sources) throws IOException {

        final Path packageDir = sourceRoot.resolve(PACKAGE_PATH);
        Files.createDirectories(packageDir);
        final List<Path> files = new ArrayList<>();

        for (final Map.Entry<String, String> source: sources.entrySet()) {

            final Path file = packageDir.resolve(source.getKey() + ".java");
            Files.writeString(file, source.getValue());
            files.add(file);
        }
        return files;
    }

    private static void compile(
        final List<Path> sources, final Path classesDir, final List<String> options,
        final @Nullable AbstractProcessor processor)
        throws IOException {

        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();

        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {

            fileManager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(classesDir));
            final JavaCompiler.CompilationTask task = compiler.getTask(null, fileManager, null, options, null,
                fileManager.getJavaFileObjectsFromPaths(sources));

            if (processor != null) {

                task.setProcessors(List.of(processor));
            }
            task.call();
        }
    }

    /**
     * What the probe resolved in the application compilation.
     *
     * @param triggered   the types the stack trigger applies to, by simple name
     * @param erasedTypes the annotation declarations reported as erased bundles
     * @param readRoles   the {@code @Secured} read roles each triggered type
     *                    resolves, in trigger order
     * @param restPaths   the {@code @ExposeRest} paths each triggered type
     *                    resolves, in trigger order
     * @param inputs      the input adapters each triggered type's adapter plan
     *                    names, in trigger order
     */
    record Resolution(
        List<String> triggered, List<String> erasedTypes, List<String> readRoles, List<String> restPaths,
        List<String> inputs) {

        /**
         * Copies the lists defensively.
         *
         * @param triggered   the types the stack trigger applies to
         * @param erasedTypes the annotation declarations reported as erased
         * @param readRoles   the read roles the triggered types resolve
         * @param restPaths   the REST paths the triggered types resolve
         * @param inputs      the input adapters the triggered types resolve
         */
        Resolution {

            triggered = List.copyOf(triggered);
            erasedTypes = List.copyOf(erasedTypes);
            readRoles = List.copyOf(readRoles);
            restPaths = List.copyOf(restPaths);
            inputs = List.copyOf(inputs);
        }
    }

    /** Resolves the stack trigger once, in the first round. */
    private static final class ProbeProcessor extends AbstractProcessor {

        /** Where the resolution is published. */
        private final AtomicReference<Resolution> sink;

        ProbeProcessor(final AtomicReference<Resolution> sink) {

            super();
            this.sink = sink;
        }

        @Override
        public Set<String> getSupportedAnnotationTypes() {

            return Set.of(TriggeredTypes.ANY_ANNOTATION);
        }

        @Override
        public SourceVersion getSupportedSourceVersion() {

            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment roundEnv) {

            final TypeElement trigger = processingEnv.getElementUtils().getTypeElement(STACK_TRIGGER);

            if (trigger == null || sink.get() != null) {

                return false;
            }
            final List<TypeElement> triggeredTypes
                = TriggeredTypes.annotatedWith(roundEnv, processingEnv.getElementUtils(), trigger);
            final List<String> triggered
                = triggeredTypes.stream().map(type -> type.getSimpleName().toString()).toList();
            final List<String> readRoles = triggeredTypes.stream()
                .flatMap(type -> new JavacSourceType(type).annotation(SECURED).stream())
                .flatMap(secured -> secured.stringArrayValue("readRoles").stream())
                .toList();
            final List<String> restPaths = triggeredTypes.stream()
                .flatMap(type -> new JavacSourceType(type).annotation(EXPOSE_REST).stream())
                .flatMap(exposeRest -> exposeRest.stringValue("value").stream())
                .toList();
            final List<String> inputs = triggeredTypes.stream()
                .flatMap(type -> SourceAdapterPlanReader.resolve(new JavacSourceType(type)).inputs().stream())
                .map(Enum::name)
                .toList();
            final List<String> erased = TriggeredTypes.annotationDeclarations(roundEnv)
                .stream()
                .filter(annotation -> BundleRetention.isErased(new JavacSourceType(annotation)))
                .map(annotation -> annotation.getSimpleName().toString())
                .toList();
            sink.set(new Resolution(triggered, erased, readRoles, restPaths, inputs));
            return false;
        }
    }
}
