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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests proving that every generated suite booting an application context names its web application
 * type, so a reactive application starts on WebFlux even with Spring MVC and the servlet API on the test class path.
 *
 * <p>
 * Each test compiles one application through the stack and test processors and scans every generated suite part
 * for {@code @SpringBootTest}, and every generated benchmark for the arguments it boots the application with. Every
 * one must name {@code spring.main.web-application-type}, and with the value of the stack serving what the suite
 * drives: an entity's controller, or its own
 * stack when it has none; the servlet stack for views and pages; for the actuator suite, the reactive stack only
 * when every entity of the application is served reactively and it declares no view.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GenerateTestsWebApplicationTypeIT {

    /** The package the declarations live in. */
    private static final String PACKAGE_PATH = "test/model";

    /** The extension of a Java source. */
    private static final String JAVA = ".java";

    /** The stack processor, named: it lives in a module this one does not depend on. */
    private static final String STACK_PROCESSOR
        = "dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor";

    /** A {@code @SpringBootTest} with its members, up to the closing parenthesis of the annotation. */
    private static final Pattern SPRING_BOOT_TEST = Pattern.compile("@SpringBootTest(\\((?:[^()]|\\([^()]*\\))*\\))?");

    /** What a generated benchmark overrides to boot the application itself. */
    private static final String BENCHMARK_BOOT = "getApplicationClass()";

    /** The arguments a generated benchmark boots the application with. */
    private static final Pattern BENCHMARK_ARGUMENTS = Pattern.compile("getExtraApplicationArgs\\(\\)\\s*\\{[^}]*}");

    /** The web application type named among a suite's inline properties or a benchmark's arguments. */
    private static final Pattern WEB_APPLICATION_TYPE
        = Pattern.compile("\"(?:--)?spring\\.main\\.web-application-type=(\\w+)\"");

    /** The servlet value. */
    private static final String SERVLET = "servlet";

    /** The reactive value. */
    private static final String REACTIVE = "reactive";

    /** The full stack and every generated test tier, benchmarks included, each entity carries. */
    private static final String STACK = "@GenerateStack\n@GenerateTests(performance = true)\n";

    /** The reactive store. */
    private static final String R2DBC = "@PersistR2dbc\n";

    /** The reactive controller. */
    private static final String REACTIVE_REST = "@ExposeReactiveRest\n";

    /** The blocking controller. */
    private static final String REST = "@ExposeRest\n";

    /** The reactive message consumers. */
    private static final String REACTIVE_MESSAGING = "@ExposeReactiveMessaging\n";

    /** The entity both applications declare reactively. */
    private static final String LEDGER = "Ledger";

    /** The entity both reactive applications declare with a reactive controller. */
    private static final String FOLIO = "Folio";

    /** What the stack assertion is about. */
    private static final String STACK_EACH_SUITE_BOOTS = "the stack each suite boots";

    /** What the view assertion is about. */
    private static final String VIEW_SUITES = "the view suites";

    /** The suffix of an entity's functional test. */
    private static final String FT = "FT";

    /** The application-wide suite. */
    private static final String ACTUATOR_FT = "ShopApplicationActuatorFT";

    /** The declared page's htmx suite. */
    private static final String PAGE_FT = "WelcomeFrontendFT";

    /** The server-rendered views. */
    private static final String FRONTEND = "@GenerateFrontend\n";

    @Test
    @DisplayName("Every suite of a reactive application boots WebFlux")
    void shouldBootTheReactiveStackForEverySuiteWhenEveryEntityIsServedReactively(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(entity(paths, LEDGER, STACK + R2DBC + REACTIVE_REST + REACTIVE_MESSAGING + "@ExposeGraphQl\n"));
        sources.add(entity(paths, "Telemetry", STACK + R2DBC + REACTIVE_MESSAGING));
        sources.add(entity(paths, FOLIO, STACK + R2DBC + REST + REACTIVE_REST));

        // Act
        compiler().compile(paths, sources);

        // Assert
        final Map<String, String> expected = new LinkedHashMap<>();
        expected.put(LEDGER + FT, REACTIVE);
        expected.put(LEDGER + "MessagingFT", REACTIVE);
        expected.put(LEDGER + "GraphQlFT", REACTIVE);
        expected.put("TelemetryMessagingFT", REACTIVE);
        expected.put(FOLIO + FT, REACTIVE);
        expected.put(LEDGER + "PT", REACTIVE);
        expected.put(ACTUATOR_FT, REACTIVE);
        final Map<String, String> stacks = webApplicationTypes(paths);
        assertThat(stacks).as(STACK_EACH_SUITE_BOOTS).containsAllEntriesOf(expected);
        assertThat(views(stacks)).as(VIEW_SUITES).isEmpty();
    }

    @Test
    @DisplayName("The views of a reactive entity boot the servlet stack, and so does the application declaring them")
    void shouldBootTheServletStackForTheViewsWhenTheEntityBehindThemIsReactive(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(page(paths));
        sources.add(entity(paths, "Board", STACK + R2DBC + REACTIVE_REST + FRONTEND));
        sources.add(entity(paths, FOLIO, STACK + R2DBC + REACTIVE_REST));

        // Act
        compiler().compile(paths, sources);

        // Assert
        final Map<String, String> expected = new LinkedHashMap<>();
        expected.put("BoardFT", REACTIVE);
        expected.put(FOLIO + FT, REACTIVE);
        expected.put(ACTUATOR_FT, SERVLET);
        assertStacks(webApplicationTypes(paths), expected, "BoardFrontendFT");
    }

    @Test
    @DisplayName("Every suite of a blocking application boots the servlet stack, a reactive entity's its own")
    void shouldBootTheStackServingEachSuiteWhenTheApplicationMixesStacks(@TempDir final Path tempDir)
        throws IOException {

        // Arrange
        final CompilationPaths paths = CompilationPaths.under(tempDir);
        final List<Path> sources = new ArrayList<>(application(paths));
        sources.add(page(paths));
        sources.add(
            entity(paths, "Note", STACK + REST + "@ExposeCli(command = \"note\")\n@ExposeMessaging\n@ExposeGraphQl\n"));
        sources.add(entity(paths, "Card", STACK + REST + FRONTEND));
        sources.add(entity(paths, LEDGER, STACK + R2DBC + REACTIVE_REST));

        // Act
        compiler().compile(paths, sources);

        // Assert
        final Map<String, String> expected = new LinkedHashMap<>();
        expected.put("NoteFT", SERVLET);
        expected.put("NotePT", SERVLET);
        expected.put("NoteCliFT", SERVLET);
        expected.put("NoteMessagingFT", SERVLET);
        expected.put("NoteGraphQlFT", SERVLET);
        expected.put("CardFT", SERVLET);
        expected.put(LEDGER + FT, REACTIVE);
        expected.put(ACTUATOR_FT, SERVLET);
        assertStacks(webApplicationTypes(paths), expected, "CardFrontendFT");
    }

    private static void assertStacks(
        final Map<String, String> stacks, final Map<String, String> expected, final String entityViews) {

        assertThat(stacks).as(STACK_EACH_SUITE_BOOTS).containsAllEntriesOf(expected);
        assertThat(views(stacks)).as(VIEW_SUITES)
            .containsKeys(PAGE_FT, entityViews)
            .allSatisfy((suite, stack) -> assertThat(stack).as(suite).isEqualTo(SERVLET));
    }

    private static ProcessorCompilation compiler() {

        return ProcessorCompilation.named(STACK_PROCESSOR, GenerateTestsProcessor.class.getName());
    }

    private static List<Path> application(final CompilationPaths paths) throws IOException {

        return List.of(
            paths.writeSource(PACKAGE_PATH + "/Nullable" + JAVA,
                "package test.model;\n\nimport java.lang.annotation.ElementType;\n"
                    + "import java.lang.annotation.Target;\n\n@Target(ElementType.TYPE_USE)\n"
                    + "public @interface Nullable {}\n"),
            paths.writeSource(PACKAGE_PATH + "/ShopApplication" + JAVA,
                "package test.model;\n\nimport dev.daymor.ultimanexus.jvm.annotation.GenerateApplication;\n"
                    + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n\n@GenerateApplication\n"
                    + "@GenerateTests\npublic final class ShopApplication {\n\n    private ShopApplication() {}\n}\n"));
    }

    private static Path page(final CompilationPaths paths) throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/Welcome" + JAVA,
            "package test.model;\n\nimport dev.daymor.ultimanexus.jvm.annotation.GeneratePage;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n\n"
                + "@GeneratePage(route = \"welcome\", title = \"Welcome\")\n@GenerateTests\n"
                + "public final class Welcome {\n\n    private Welcome() {}\n}\n");
    }

    private static Path entity(final CompilationPaths paths, final String name, final String annotations)
        throws IOException {

        return paths.writeSource(PACKAGE_PATH + "/" + name + JAVA,
            "package test.model;\n"
                + "\n"
                + "import java.util.UUID;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeGraphQl;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveMessaging;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;\n"
                + "import dev.daymor.ultimanexus.jvm.annotation.PersistR2dbc;\n"
                + "\n"
                + "@GenerateDto(mode = GenerateDtoMode.NONE)\n"
                + annotations
                + "public record "
                + name
                + "(@Nullable UUID id, String label) {}\n");
    }

    // Every generated source booting a context is scanned, whatever its name: a suite left without the property
    // fails here even when no expectation names it.
    private static Map<String, String> webApplicationTypes(final CompilationPaths paths) throws IOException {

        final Map<String, String> stacks = new LinkedHashMap<>();
        final List<String> missing = new ArrayList<>();

        try (Stream<Path> files = Files.walk(paths.generatedDir())) {

            for (final Path file: files.filter(Files::isRegularFile)
                .filter(path -> path.toString().endsWith(JAVA))
                .sorted()
                .toList()) {

                final Optional<String> boot = bootOf(Files.readString(file));

                if (boot.isEmpty()) {

                    continue;
                }
                final String suite = file.getFileName().toString().replace(JAVA, "");
                final Matcher type = WEB_APPLICATION_TYPE.matcher(boot.get());

                if (type.find()) {

                    stacks.put(suite, type.group(1));
                } else {

                    missing.add(suite + ": " + boot.get());
                }
            }
        }
        assertThat(missing).as("suites booting a context without naming the web application type").isEmpty();
        return stacks;
    }

    // How the suite boots the application: its @SpringBootTest, or for a benchmark, which starts the application
    // itself,
    // the arguments it starts it with.
    private static Optional<String> bootOf(final String source) {

        final Matcher annotation = SPRING_BOOT_TEST.matcher(source);

        if (annotation.find()) {

            return Optional.of(annotation.group());
        }

        if (!source.contains(BENCHMARK_BOOT)) {

            return Optional.empty();
        }
        return Optional.of(benchmarkArguments(source));
    }

    private static String benchmarkArguments(final String source) {

        final Matcher arguments = BENCHMARK_ARGUMENTS.matcher(source);

        if (arguments.find()) {

            return arguments.group();
        }
        return BENCHMARK_BOOT;
    }

    private static Map<String, String> views(final Map<String, String> stacks) {

        final Map<String, String> views = new LinkedHashMap<>();

        stacks.forEach((suite, stack) -> {

            if (suite.contains("Frontend") || suite.contains("Render")) {

                views.put(suite, stack);
            }
        });
        return views;
    }
}
