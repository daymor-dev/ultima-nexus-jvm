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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import javax.annotation.processing.Processor;
import javax.tools.Diagnostic;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationPaths;
import dev.daymor.ultimanexus.jvm.processor.common.testing.CompilationResult;
import dev.daymor.ultimanexus.jvm.processor.common.testing.ProcessorCompilation;
import dev.daymor.ultimanexus.jvm.processor.java.spring.EntityMetadataReport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.stack.StackProcessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves one declaration reads into the same entity metadata whether it is a top-level {@code @GenerateStack} type or
 * an entity declared inside {@code @GenerateApplication}.
 *
 * <p>
 * Each case is written once and compiled through both front ends with the metadata report switched on; the facets the
 * report lists (identifier, properties, embeddables, operations, capabilities, row ownership, tenancy, inheritance,
 * adapters) must be equal line for line. The DTO topology is the one facet that differs by design: the application
 * front end writes no DTO layer, so an entity inside it is its own domain model whatever trigger it carries. A front
 * end that stopped applying an annotation, or applied it differently, fails here for every case that uses it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityMetadataParityIT {

    /** The facet naming the DTO topology, which an entity inside an application does not take from its triggers. */
    private static final String TOPOLOGY_FACET = "typology";

    /** The topology of an entity that is its own domain model. */
    private static final String SAME_TOPOLOGY = "isSame=true";

    /** The report option, switched on for every compilation. */
    private static final String REPORT_OPTION = EntityMetadataReport.OPTION;

    /** The record components of an entity with an id and a code. */
    private static final String CODED = "@Nullable UUID id, String code";

    /** How many characters around the first difference of a facet the failure shows. */
    private static final int WINDOW = 150;

    /** The stack annotation of a case. */
    private static final String STACK = "@GenerateStack(%s)";

    /** The entity of a case. */
    private static final String VOUCHER = "record Voucher(%s) {}";

    /** The value type of the nested-value case. */
    private static final String ADDRESS = "record Address(String street) {}";

    /** The lines every probe starts with. */
    private static final List<String> PRELUDE = List.of("package probe;", "import java.util.UUID;",
        "import org.jspecify.annotations.Nullable;", "import dev.daymor.ultimanexus.jvm.annotation.*;");

    /** The top-level declaration of a case: the stack attributes, the annotations, the components. */
    private static final String STANDALONE = String.join("\n", STACK, "%s", VOUCHER, ADDRESS);

    /** The same declaration inside an application. */
    private static final String APPLICATION
        = String.join("\n", "@GenerateApplication", "interface Shop {", STACK, "%s", VOUCHER, "}", ADDRESS);

    static Stream<Arguments> cases() {

        return Stream
            .of(new Case("plain", "", "", CODED),
                new Case("capabilities",
                    "entity = @EntityConfig(versioned = true, auditable = true, softDelete = true)", "", CODED),
                new Case("operations",
                    "operations = {CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL}", "", CODED),
                new Case("row ownership", "", "@OwnedBy(\"owner\")", CODED + ", String owner"),
                new Case("tenant scope", "", "@TenantScoped", CODED),
                new Case("persistence tuning", "", "@Persistence(immutable = true)", CODED),
                new Case("nested value", "", "", CODED + ", Address address"))
            .map(Arguments::of);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void shouldReadTheSameMetadataWhenTheEntityIsTopLevelOrInsideAnApplication(
        final Case probe, @TempDir final Path directory)
        throws IOException {

        final List<String> standalone
            = facetsOf(probe.in(STANDALONE), StackProcessor.class, directory.resolve("stack"));
        final List<String> application
            = facetsOf(probe.in(APPLICATION), ApplicationProcessor.class, directory.resolve("application"));

        assertThat(differences(withoutTopology(standalone), withoutTopology(application)))
            .as("the facets of the entity inside @GenerateApplication that differ from the top-level entity")
            .isEmpty();
        assertThat(topology(application)).as("the application front end keeps the entity as its domain model")
            .contains(SAME_TOPOLOGY);
    }

    private static List<String> withoutTopology(final List<String> facets) {

        return facets.stream().filter(facet -> !facet.startsWith(TOPOLOGY_FACET)).toList();
    }

    private static String topology(final List<String> facets) {

        return facets.stream().filter(facet -> facet.startsWith(TOPOLOGY_FACET)).findFirst().orElse("");
    }

    private static List<String> differences(final List<String> expected, final List<String> actual) {

        final List<String> differing = new ArrayList<>();

        for (int line = 0; line < Math.max(expected.size(), actual.size()); line++) {

            final String left = at(expected, line);
            final String right = at(actual, line);

            if (!left.equals(right)) {

                final int from = Math.max(0, firstDifference(left, right) - 20);
                differing.add(left.substring(0,
                    Math.max(0, left.indexOf(':'))) + " top-level from " + from + ": " + clip(left, from));
                differing.add(left.substring(0,
                    Math.max(0, left.indexOf(':'))) + " application from " + from + ": " + clip(right, from));
            }
        }
        return differing;
    }

    private static String at(final List<String> lines, final int line) {

        if (line < lines.size()) {

            return lines.get(line);
        }
        return "";
    }

    private static int firstDifference(final String left, final String right) {

        int index = 0;

        while (index < left.length() && index < right.length() && left.charAt(index) == right.charAt(index)) {

            index++;
        }
        return index;
    }

    private static String clip(final String text, final int from) {

        return text.substring(Math.min(from, text.length()), Math.min(from + WINDOW, text.length()));
    }

    private static
        List<String> facetsOf(final String source, final Class<? extends Processor> processor, final Path directory)
            throws IOException {

        final CompilationPaths paths = CompilationPaths.under(Files.createDirectories(directory));
        paths.writeSource("Probe.java", source);
        final CompilationResult result = ProcessorCompilation.of(processor)
            .withoutSourcePath()
            .withOption(REPORT_OPTION, "true")
            .compileAll(paths);
        final List<String> facets = result.messages(Diagnostic.Kind.NOTE)
            .stream()
            .filter(note -> note.startsWith(EntityMetadataReport.HEADING + "Voucher"))
            .flatMap(String::lines)
            .skip(1)
            .map(String::strip)
            .toList();

        assertThat(facets).as("the report, with the compiler saying %s", result.diagnostics()).isNotEmpty();
        return facets;
    }

    /**
     * One declaration shape.
     *
     * @param name       what the case exercises.
     * @param stackAttrs the attributes of the {@code @GenerateStack} the entity carries.
     * @param annotation further annotations on the entity.
     * @param components the record components of the entity.
     */
    private record Case(String name, String stackAttrs, String annotation, String components) {

        String in(final String template) {

            return String.join("\n", PRELUDE) + "\n" + template.formatted(stackAttrs, annotation, components);
        }

        @Override
        public String toString() {

            return name;
        }
    }
}
