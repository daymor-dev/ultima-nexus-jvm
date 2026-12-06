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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the property extraction production runs on really-compiled Java.
 *
 * <p>
 * Only a real compiler settles this: the element model's treatment of inherited
 * accessors, type-use annotations, and record components is what the reader
 * ultimately describes, and mocked elements agree with a reader's bugs. The
 * relationship probes matter most — a reader can report every property name and
 * type correctly while contributing no association at all, which is invisible to
 * a name-and-type assertion but silently stops composite keys, link controllers,
 * and join entities from being generated.
 * </p>
 *
 * <p>
 * Sources are built by concatenation rather than with text blocks, because the
 * project's formatter reformats a text block's contents as if it were
 * surrounding code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PropertyReaderEquivalenceIT {

    /** The package every compiled probe source declares. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** The simple name every compiled probe type uses. */
    private static final String TYPE_NAME = "Voucher";

    /** Imports used by the annotated probes. */
    private static final String IMPORTS = "import java.util.UUID;\n" + "import org.jspecify.annotations.Nullable;\n\n";

    /** The property name asserted by several probes. */
    private static final String CODE = "code";

    /** The qualified name of the nullability annotation. */
    private static final String NULLABLE_FQN = "org.jspecify.annotations.Nullable";

    /** Declaration opening the class probes. */
    private static final String CLASS_HEAD = "public class Voucher {\n\n";

    /** The import the collection probes add. */
    private static final String LIST_IMPORT = "import java.util.List;\n\n";

    /** A companion entity the relationship probes point at. */
    private static final Map<String,
        String> CUSTOMER = Map.of("Customer",
            PACKAGE_LINE
                + "import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;\n"
                + "import java.util.UUID;\n\n"
                + "@GenerateStack\n"
                + "public record Customer(UUID id, String name) {}\n");

    @Test
    @DisplayName("Should read a record's property names in declaration order")
    void shouldReadRecordProperties(@TempDir final Path tempDir) throws IOException {

        final String source
            = PACKAGE_LINE + IMPORTS + "public record Voucher(@Nullable UUID id, String code, int amount) {}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source);

        assertThat(outcome.names()).containsExactly("id", CODE, "amount");
    }

    @Test
    @DisplayName("Should read a class's instance fields, skipping statics")
    void shouldReadClassFields(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + IMPORTS
            + CLASS_HEAD
            + "    private static final String IGNORED = \"x\";\n\n"
            + "    private UUID id;\n\n"
            + "    private String code;\n}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source);

        assertThat(outcome.names()).containsExactly("id", CODE);
    }

    @Test
    @DisplayName("Should read an interface's accessor-backed properties")
    void shouldReadInterfaceAccessors(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + IMPORTS
            + "public interface Voucher {\n\n"
            + "    @Nullable UUID getId();\n\n"
            + "    String getCode();\n\n"
            + "    boolean isActive();\n}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source);

        assertThat(outcome.names()).containsExactly("id", CODE, "active");
    }

    @Test
    @DisplayName("Should propagate the annotations written on a record component")
    void shouldPropagateComponentAnnotations(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + IMPORTS + "public record Voucher(@Nullable UUID id, String code) {}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source);

        assertThat(outcome.annotations()).containsExactly(NULLABLE_FQN);
    }

    @Test
    @DisplayName("Should propagate the annotations written on a class field")
    void shouldPropagateFieldAnnotations(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + IMPORTS
            + CLASS_HEAD
            + "    @Deprecated\n    private String code;\n\n"
            + "    private @Nullable UUID id;\n}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source);

        assertThat(outcome.annotations()).containsExactly("java.lang.Deprecated", NULLABLE_FQN);
    }

    @Test
    @DisplayName("Should infer a many-to-one from a single reference to an entity")
    void shouldInferManyToOneFromEntityReference(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + IMPORTS + "public record Voucher(UUID id, Customer customer) {}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source, CUSTOMER);

        assertThat(outcome.relationships()).containsExactly("customer=MANY_TO_ONE->test.model.CustomerEntity");
    }

    @Test
    @DisplayName("Should infer a one-to-many from a collection of an entity")
    void shouldInferOneToManyFromEntityCollection(@TempDir final Path tempDir) throws IOException {

        final String source
            = PACKAGE_LINE + IMPORTS + LIST_IMPORT + "public record Voucher(UUID id, List<Customer> customers) {}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source, CUSTOMER);

        assertThat(outcome.relationships()).containsExactly("customers=ONE_TO_MANY->test.model.CustomerEntity");
    }

    @Test
    @DisplayName("Should leave a scalar property without any relationship")
    void shouldLeaveScalarPropertyWithoutRelationship(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + IMPORTS + "public record Voucher(UUID id, String code) {}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source);

        assertThat(outcome.relationships()).isEmpty();
    }

    @Test
    @DisplayName("Should overlay the written @Relationship attributes on the inferred association")
    void shouldOverlayRelationshipAttributes(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + IMPORTS
            + "import dev.daymor.ultimanexus.jvm.annotation.Relationship;\n"
            + LIST_IMPORT
            + "public record Voucher(UUID id,\n"
            + "    @Relationship(bidirectional = true, orphanRemoval = true) List<Customer> customers) {}\n";

        final ExtractionOutcome outcome = ExtractionProbe.extract(tempDir, TYPE_NAME, source, CUSTOMER);

        assertThat(outcome.relationshipDetails())
            .containsExactly("customers=ONE_TO_MANY mappedBy=customers orphanRemoval=true");
    }

    /**
     * What the extractor reported for the compiled type.
     *
     * @param names               the property names, in declaration order
     * @param annotations         the propagated annotations, sorted
     * @param relationships       one {@code field=TYPE->target} entry per
     *                            association
     * @param relationshipDetails one entry per association carrying the overlaid
     *                            mapping attributes
     */
    record ExtractionOutcome(
        List<String> names, List<String> annotations, List<String> relationships, List<String> relationshipDetails) {

        /**
         * Creates an outcome with defensive copies.
         *
         * @param names               the property names
         * @param annotations         the propagated annotations
         * @param relationships       the inferred associations
         * @param relationshipDetails the associations' mapping attributes
         */
        ExtractionOutcome {

            names = List.copyOf(names);
            annotations = List.copyOf(annotations);
            relationships = List.copyOf(relationships);
            relationshipDetails = List.copyOf(relationshipDetails);
        }
    }
}
