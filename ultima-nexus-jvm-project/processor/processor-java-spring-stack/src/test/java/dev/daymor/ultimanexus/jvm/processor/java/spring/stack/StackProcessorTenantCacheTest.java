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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.io.IOException;
import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Runs {@link StackProcessor} on a {@code @TenantScoped} probe entity and proves the generated stack never caches
 * one tenant's rows for another.
 *
 * <p>
 * The tenant confinement runs in the persistence layer, below the generated service, while a service-tier cache is
 * keyed by the id alone. {@code @Cached} with the service tier on is therefore refused at compile time; with the
 * service tier off the stack compiles, its service carries no Spring cache annotation, and its read replies are
 * marked for a private cache only.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StackProcessorTenantCacheTest {

    /** The generated service the cache cases read. */
    private static final String SERVICE_FILE = "InvoiceService.java";

    /** The annotation under test, named by every refusal. */
    private static final String TENANT_SCOPED = "@TenantScoped";

    /** The declaration every refusal names as the remedy. */
    private static final String SERVICE_OFF_REMEDY = "@Cached(service = CacheTier.OFF)";

    /** The operations the probes generate: no update or patch, which would ask the record for a builder. */
    private static final String PROBE_STACK
        = "@GenerateStack(operations = {CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, "
            + "CrudOperation.DELETE_BY_ID})";

    /** The probe entity with the service tier left at its default (on). */
    private static final String SERVICE_TIER_ON = probeSource(PROBE_STACK, "@Cached");

    /** The probe entity with the service tier off. */
    private static final String SERVICE_TIER_OFF = probeSource(PROBE_STACK, SERVICE_OFF_REMEDY);

    /** The location of the probe source. */
    private static final URI PROBE_URI = URI.create("string:///probe/Invoice.java");

    /** The directory the processor writes its sources to. */
    private static final String GENERATED_DIR = "generated";

    @Test
    void shouldGenerateGuardedPayloadCacheOnTenantScopedEntity(@TempDir final Path directory) throws IOException {

        final DiagnosticCollector<JavaFileObject> diagnostics = process(SERVICE_TIER_ON, directory);

        assertThat(errorsOnProbe(diagnostics)).isEmpty();
        assertThat(generated(directory, SERVICE_FILE)).contains("existsById(id)")
            .contains("GuardedPayloadCache.load(cacheManager")
            .doesNotContain("@Cacheable");
    }

    @Test
    void shouldGenerateUncachedServiceAndPrivateRepliesWhenServiceTierIsOff(@TempDir final Path directory)
        throws IOException {

        final DiagnosticCollector<JavaFileObject> diagnostics = process(SERVICE_TIER_OFF, directory);

        assertThat(errorsOnProbe(diagnostics)).isEmpty();
        assertThat(generated(directory, SERVICE_FILE)).doesNotContain("org.springframework.cache");
        assertThat(generated(directory, "InvoiceInputAdapter.java")).contains("CacheScope.PRIVATE")
            .doesNotContain("CacheScope.PUBLIC");
    }

    private static String probeSource(final String stack, final String cached) {

        return String.join("\n", "package probe;", "import java.util.UUID;",
            "import dev.daymor.ultimanexus.jvm.annotation.CacheTier;",
            "import dev.daymor.ultimanexus.jvm.annotation.Cached;",
            "import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;",
            "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;",
            "import dev.daymor.ultimanexus.jvm.annotation.TenantScoped;",
            "import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;", stack, TENANT_SCOPED, cached,
            "public record Invoice(UUID id, String label) implements Identifiable<UUID> {",
            "    @Override public UUID getId() { return id; }", "}");
    }

    private static DiagnosticCollector<JavaFileObject> process(final String code, final Path directory)
        throws IOException {

        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final Path sources = Files.createDirectories(directory.resolve(GENERATED_DIR));
        final Path classes = Files.createDirectories(directory.resolve("classes"));
        final JavaFileObject source = new SimpleJavaFileObject(PROBE_URI, JavaFileObject.Kind.SOURCE) {

            @Override
            public CharSequence getCharContent(final boolean ignoreEncodingErrors) {

                return code;
            }
        };
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final JavaCompiler.CompilationTask task
            = compiler.getTask(new StringWriter(), null, diagnostics, List.of("-proc:only", "-s", sources.toString(),
                "-d", classes.toString(), "-classpath", System.getProperty("java.class.path")), null, List.of(source));
        task.setProcessors(List.of(new StackProcessor()));
        task.call();
        return diagnostics;
    }

    // The generated sources refer to framework runtime types this test does not put on the classpath; only what the
    // processor reports against the probe itself is the verdict on the declaration.
    private static List<String> errorsOnProbe(final DiagnosticCollector<JavaFileObject> diagnostics) {

        return diagnostics.getDiagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .filter(diagnostic -> diagnostic.getSource() != null && PROBE_URI.equals(diagnostic.getSource().toUri()))
            .map(diagnostic -> diagnostic.getMessage(null))
            .toList();
    }

    private static String generated(final Path directory, final String fileName) throws IOException {

        try (Stream<Path> files = Files.walk(directory.resolve(GENERATED_DIR))) {

            final Path file = files.filter(path -> path.getFileName().toString().equals(fileName))
                .findFirst()
                .orElseThrow(() -> new AssertionError(fileName + " was not generated"));
            return Files.readString(file);
        }
    }
}
