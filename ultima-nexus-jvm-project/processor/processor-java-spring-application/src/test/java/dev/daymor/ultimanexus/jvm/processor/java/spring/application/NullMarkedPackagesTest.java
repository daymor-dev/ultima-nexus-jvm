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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.io.StringWriter;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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
 * Proves the application processor generates a {@code @NullMarked} {@code package-info.java} for the packages of the
 * compilation that have none, only when the build asks for it, never over a hand-written one, and not for a package
 * the build excludes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NullMarkedPackagesTest {

    /** The switch option. */
    private static final String OPTION = "ultimanexus.nullmarked";

    /** The annotation text. */
    private static final String MARKED = "@NullMarked";

    /** A package name that is not one. */
    private static final String BAD = "com.example.1bad";

    /** The opt-out option. */
    private static final String EXCLUDE_OPTION = OPTION + ".exclude";

    /** The switch. */
    private static final String ENABLE = "-A" + OPTION + "=true";

    /** The opt-out list. */
    private static final String EXCLUDE = "-A" + EXCLUDE_OPTION + "=";

    /** A package of the compilation. */
    private static final String SHOP = "com.example.shop";

    /** Where the package-info of the shop package is written. */
    private static final String SHOP_INFO = "com/example/shop/package-info.java";

    /** Where the package-info of the billing package is written. */
    private static final String BILLING_INFO = "com/example/shop/billing/package-info.java";

    /** Where the package-info of the legacy package is written. */
    private static final String LEGACY_INFO = "com/example/shop/legacy/package-info.java";

    /** A type in the shop package. */
    private static final JavaFileObject PLAIN
        = source("com/example/shop/Plain", "package com.example.shop; class Plain {}");

    /** A second type in the shop package. */
    private static final JavaFileObject OTHER
        = source("com/example/shop/Other", "package com.example.shop; class Other {}");

    /** A type in a sub-package. */
    private static final JavaFileObject BILLING
        = source("com/example/shop/billing/Invoice", "package com.example.shop.billing; class Invoice {}");

    /** A type in another sub-package. */
    private static final JavaFileObject LEGACY
        = source("com/example/shop/legacy/Old", "package com.example.shop.legacy; class Old {}");

    /** The JSpecify annotation, compiled with the sources so the test does not depend on the test classpath. */
    private static final JavaFileObject MARKER = source("org/jspecify/annotations/NullMarked",
        "package org.jspecify.annotations; public @interface NullMarked {}");

    /** The opposite JSpecify annotation. */
    private static final JavaFileObject UNMARKER = source("org/jspecify/annotations/NullUnmarked",
        "package org.jspecify.annotations; public @interface NullUnmarked {}");

    private static JavaFileObject source(final String path, final String code) {

        return new SimpleJavaFileObject(URI.create("string:///" + path + ".java"), JavaFileObject.Kind.SOURCE) {

            @Override
            public CharSequence getCharContent(final boolean ignoreEncodingErrors) {

                return code;
            }
        };
    }

    private static Result compile(
        final Path directory, final String classpath, final List<String> options, final JavaFileObject... sources)
        throws IOException {

        final Path generated = Files.createDirectory(directory.resolve("gen"));
        final Path output = Files.createDirectory(directory.resolve("out"));
        final List<String> arguments = new ArrayList<>(
            List.of("-proc:only", "-classpath", classpath, "-d", output.toString(), "-s", generated.toString()));
        arguments.addAll(options);
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final JavaCompiler.CompilationTask task = ToolProvider.getSystemJavaCompiler()
            .getTask(new StringWriter(), null, diagnostics, arguments, null, List.of(sources));
        task.setProcessors(List.of(new ApplicationProcessor()));
        return new Result(task.call(), diagnostics.getDiagnostics(), generated);
    }

    private static Result compile(final Path directory, final List<String> options, final JavaFileObject... sources)
        throws IOException {

        final List<JavaFileObject> all = new ArrayList<>(List.of(sources));
        all.add(MARKER);
        all.add(UNMARKER);
        return compile(directory, System.getProperty("java.class.path"), options, all.toArray(JavaFileObject[]::new));
    }

    @Test
    void generatesNothingUnlessTheBuildAsksForIt(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(), PLAIN);

        assertThat(result.success()).isTrue();
        assertThat(result.generated().resolve(SHOP_INFO)).doesNotExist();
    }

    @Test
    void generatesOneNullMarkedPackageInfoPerPackageWithoutOne(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(ENABLE), PLAIN, OTHER, BILLING);

        assertThat(result.success()).as(result.errors()).isTrue();
        assertThat(result.generated().resolve(SHOP_INFO)).content()
            .contains(MARKED)
            .contains("package " + SHOP + ";")
            .contains("import org.jspecify.annotations.NullMarked;");
        assertThat(result.generated().resolve(BILLING_INFO)).content()
            .contains(MARKED)
            .contains("package com.example.shop.billing;");
    }

    @Test
    void neverOverwritesExistingPackageInfo(@TempDir final Path directory) throws IOException {

        final JavaFileObject handWritten = source("com/example/shop/package-info",
            "@org.jspecify.annotations.NullUnmarked package com.example.shop;");

        final Result result = compile(directory, List.of(ENABLE), PLAIN, handWritten, BILLING);

        assertThat(result.success()).as(result.errors()).isTrue();
        assertThat(result.generated().resolve(SHOP_INFO)).doesNotExist();
        assertThat(result.generated().resolve(BILLING_INFO)).exists();
    }

    @Test
    void skipsAnExcludedPackageAndItsSubPackagesOnlyWhenTheyAreListed(@TempDir final Path directory)
        throws IOException {

        final Result result = compile(directory,
            List.of(ENABLE, EXCLUDE + "com.example.shop.legacy, com.example.shop.billing.*"), PLAIN, BILLING, LEGACY,
            source("com/example/shop/billing/deep/Deep", "package com.example.shop.billing.deep; class Deep {}"));

        assertThat(result.success()).as(result.errors()).isTrue();
        assertThat(result.generated().resolve(LEGACY_INFO)).doesNotExist();
        assertThat(result.generated().resolve(BILLING_INFO)).doesNotExist();
        assertThat(result.generated().resolve("com/example/shop/billing/deep/package-info.java")).doesNotExist();
        assertThat(result.generated().resolve(SHOP_INFO)).exists();
    }

    @Test
    void doesNotTouchTheUnnamedPackage(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(ENABLE), source("Plain", "class Plain {}"));

        assertThat(result.success()).as(result.errors()).isTrue();
        assertThat(result.generated().resolve("package-info.java")).doesNotExist();
    }

    @Test
    void reportsWhenJspecifyIsMissingFromTheClasspath(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, "", List.of(ENABLE), PLAIN);

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).contains(OPTION).contains("org.jspecify:jspecify");
    }

    @Test
    void reportsNonBooleanValue(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of("-A" + OPTION + "=yes"), PLAIN);

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).contains(OPTION).contains("true or false");
    }

    @Test
    void reportsExcludeEntryThatIsNotPackageName(@TempDir final Path directory) throws IOException {

        final Result result = compile(directory, List.of(ENABLE, EXCLUDE + BAD), PLAIN);

        assertThat(result.success()).isFalse();
        assertThat(result.errors()).contains(EXCLUDE_OPTION).contains(BAD);
    }

    @Test
    void declaresBothOptionsSoWerrorBuildsAcceptThem() {

        assertThat(new ApplicationProcessor().getSupportedOptions()).contains(OPTION, EXCLUDE_OPTION);
    }

    private record Result(boolean success, List<Diagnostic<? extends JavaFileObject>> diagnostics, Path generated) {

        String errors() {

            return diagnostics.stream()
                .filter(diagnostic -> diagnostic.getKind() == Diagnostic.Kind.ERROR)
                .map(diagnostic -> diagnostic.getMessage(null))
                .reduce("", String::concat);
        }
    }
}
