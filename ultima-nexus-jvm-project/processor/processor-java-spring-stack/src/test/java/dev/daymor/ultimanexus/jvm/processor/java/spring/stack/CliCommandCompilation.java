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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;

import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Compiles the {@code find-by-business-key} subcommand with {@code javac} against stand-ins of what picocli,
 * Spring and the framework runtime provide.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CliCommandCompilation {

    /** The package of the generated entity and its service. */
    private static final String PACKAGE = "com.example";

    /** The class the generated subcommand is nested in. */
    private static final String HOLDER = "Holder";

    /** The source file suffix. */
    private static final String JAVA = ".java";

    /** The package of the contracts the binders live in. */
    private static final String EVENT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.event";

    /** The package of the readable input ports. */
    private static final String PORT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.port.input.readable";

    /** The simple name of the lookup use case. */
    private static final String PORT_TYPE = "InputPortFindByBusinessKey";

    /** The package of the command-line runtime. */
    private static final String CLI_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.cli";

    /** The package of the serializer. */
    private static final String SERIALIZER_PACKAGE = "dev.daymor.ultimanexus.jvm.adapter.serializer";

    /** The picocli surface the generated command uses. */
    private static final String PICOCLI
        = """
          package picocli;
          public class CommandLine {
              public java.io.PrintWriter getOut() { return null; }
              public java.io.PrintWriter getErr() { return null; }
              @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
              public @interface Command {
                String name() default "";
                String description() default "";
                Class<?>[] subcommands() default {};
            }
              @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
              public @interface Parameters {
                String index() default "";
                String paramLabel() default "";
                String description() default "";
            }
              @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
              public @interface Option { String[] names() default {}; String description() default ""; }
              @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME)
              public @interface Spec { }
              public static class Model {
                  public static class CommandSpec { public CommandLine commandLine() { return null; } }
              }
          }
          """;

    /** The provider the command resolves the binders and the principal through. */
    private static final String OBJECT_PROVIDER = """
                                                  package org.springframework.beans.factory;
                                                  public interface ObjectProvider<T> {
                                                      T getIfAvailable(java.util.function.Supplier<T> fallback);
                                                  }
                                                  """;

    /** The serializer the lookup prints through. */
    private static final String SERIALIZER = """
                                             package dev.daymor.ultimanexus.jvm.adapter.serializer;
                                             public interface BaseSerializer<S> { S serialize(Object value); }
                                             """;

    /** The binder the lookup runs inside. */
    private static final String TENANT_BINDER
        = """
          package dev.daymor.ultimanexus.jvm.application.contract.event;
          public interface InboundTenantBinder {
              static InboundTenantBinder noop() { return null; }
              InboundTenantBinder actingAs(InboundPrincipalBinder binder, InboundPrincipal principal);
          }
          """;

    /** The principal binder. */
    private static final String PRINCIPAL_BINDER
        = """
          package dev.daymor.ultimanexus.jvm.application.contract.event;
          public interface InboundPrincipalBinder { static InboundPrincipalBinder noop() { return null; } }
          """;

    /** The principal contract. */
    private static final String PRINCIPAL = """
                                            package dev.daymor.ultimanexus.jvm.application.contract.event;
                                            public interface InboundPrincipal { }
                                            """;

    /** The configured command-line principal. */
    private static final String CLI_PRINCIPAL
        = String.join("\n", pack(EVENT_PACKAGE), "public final class CliPrincipal implements InboundPrincipal {",
            "    public static CliPrincipal anonymous() { return null; }", "}");

    /** The use case the lookup drives. */
    private static final String INPUT_PORT = String.join("\n", pack(PORT_PACKAGE),
        "public interface InputPortFindByBusinessKey<K, M> { M findByBusinessKey(K key); }");

    /** The lookup runtime. */
    private static final String LOOKUP = String.join("\n", pack(CLI_PACKAGE),
        imported(EVENT_PACKAGE, "InboundTenantBinder"), imported(PORT_PACKAGE, PORT_TYPE),
        imported(SERIALIZER_PACKAGE, "BaseSerializer"), "public final class CliBusinessKeyLookup<K, M> {",
        "    public CliBusinessKeyLookup(BaseSerializer<String> serializer, InputPortFindByBusinessKey<K, M> port,",
        "        InboundTenantBinder binder) { }",
        "    public int run(K key, String tenant, java.io.PrintWriter out, java.io.PrintWriter err) { return 0; }",
        "}");

    /** The entity the service reads. */
    private static final String ENTITY = "package com.example;\npublic class DispatchEntity { }\n";

    /** The service. */
    private static final String SERVICE = String.join("\n", "package com.example;", imported(PORT_PACKAGE, PORT_TYPE),
        "public class DispatchService implements InputPortFindByBusinessKey<%s, DispatchEntity> {",
        "    public DispatchEntity findByBusinessKey(%s key) { return null; }", "}");

    private CliCommandCompilation() {

        // Not instantiable
    }

    private static String pack(final String name) {

        return "package " + name + ';';
    }

    private static String imported(final String owner, final String type) {

        return "import " + owner + '.' + type + ';';
    }

    static List<String> errors(final Path directory, final EntityMetadata metadata, final String keyType)
        throws IOException {

        final TypeSpec holder = TypeSpec.classBuilder(HOLDER)
            .addModifiers(Modifier.PUBLIC)
            .addType(CliBusinessKeyCommand.of(metadata).orElseThrow().type())
            .build();
        final Map<String, String> sources
            = Map.ofEntries(Map.entry(PACKAGE + "." + HOLDER, JavaFile.builder(PACKAGE, holder).build().toString()),
                Map.entry(PACKAGE + ".DispatchEntity", ENTITY),
                Map.entry(PACKAGE + ".DispatchService", SERVICE.formatted(keyType, keyType)),
                Map.entry("picocli.CommandLine", PICOCLI),
                Map.entry("org.springframework.beans.factory.ObjectProvider", OBJECT_PROVIDER),
                Map.entry(SERIALIZER_PACKAGE + ".BaseSerializer", SERIALIZER),
                Map.entry(EVENT_PACKAGE + ".InboundTenantBinder", TENANT_BINDER),
                Map.entry(EVENT_PACKAGE + ".InboundPrincipalBinder", PRINCIPAL_BINDER),
                Map.entry(EVENT_PACKAGE + ".InboundPrincipal", PRINCIPAL),
                Map.entry(EVENT_PACKAGE + ".CliPrincipal", CLI_PRINCIPAL),
                Map.entry(PORT_PACKAGE + "." + PORT_TYPE, INPUT_PORT),
                Map.entry(CLI_PACKAGE + ".CliBusinessKeyLookup", LOOKUP));
        final List<String> files = new ArrayList<>();

        for (final Map.Entry<String, String> source: sources.entrySet()) {

            final Path file = directory.resolve(source.getKey().replace('.', '/') + JAVA);
            Files.createDirectories(file.getParent());
            files.add(Files.writeString(file, source.getValue()).toString());
        }
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final Path classes = Files.createDirectories(directory.resolve("classes"));

        compiler
            .getTask(new StringWriter(), null, diagnostics, List.of("-proc:none", "-d", classes.toString()), null,
                compiler.getStandardFileManager(null, null, null).getJavaFileObjectsFromStrings(files))
            .call();
        return diagnostics.getDiagnostics()
            .stream()
            .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
            .map(diagnostic -> diagnostic.getMessage(null))
            .toList();
    }
}
