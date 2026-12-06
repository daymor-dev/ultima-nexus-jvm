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

package dev.daymor.ultimanexus.jvm.processor.source.javac;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceMethod;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests reading a really-compiled Java type through the neutral
 * source model.
 *
 * <p>
 * These run the actual compiler rather than mocking the element model, so they
 * verify the model against javac's real behaviour — the baseline the Kotlin
 * backend has to match.
 * </p>
 *
 * <p>
 * The sources under test are built by concatenation rather than with text
 * blocks: the project's Java formatter reformats a text block's contents as if
 * it were surrounding code, which corrupts embedded Java.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JavacSourceModelIT {

    /** The package every compiled probe source declares. */
    private static final String PACKAGE_LINE = "package test.model;\n\n";

    /** The simple name every compiled probe type uses. */
    private static final String TYPE_NAME = "Voucher";

    /** Imports shared by the nullability probes. */
    private static final String NULLABLE_IMPORTS
        = "import java.util.UUID;\n" + "import org.jspecify.annotations.Nullable;\n\n";

    /** The property name asserted by several probes. */
    private static final String CODE = "code";

    /** The warning name asserted by the attribute probes. */
    private static final String UNCHECKED = "unchecked";

    /** Body of the record carrying an annotated method, minus the annotation. */
    private static final String TAGGED_METHOD_TAIL
        = "    public String tagged() {\n\n" + "        return code;\n" + "    }\n" + "}\n";

    /** Declaration opening the record carrying an annotated method. */
    private static final String TAGGED_RECORD_HEAD = "public record Voucher(String code) {\n\n";

    /** The boolean property name asserted by the accessor probes. */
    private static final String ACTIVE = "active";

    /** A record declaring one nullable and one non-null component. */
    private static final String NULLABLE_RECORD = "public record Voucher(@Nullable UUID id, String code) {}\n";

    /** Declaration opening the interface probes. */
    private static final String INTERFACE_HEAD = "public interface Voucher {\n\n";

    /** A plain string accessor shared by the interface probes. */
    private static final String GET_CODE = "    String getCode();\n\n";

    @Test
    @DisplayName("Should read a record's shape, properties, and order")
    void shouldReadRecordShapeAndPropertiesInDeclarationOrder(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + NULLABLE_IMPORTS
            + "public record Voucher(@Nullable UUID id, String code, double percent, boolean active) {}\n";

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.shape()).isEqualTo(SourceShape.RECORD);
        assertThat(captured.propertyNames()).containsExactly("id", CODE, "percent", ACTIVE);
        assertThat(captured.qualifiedName()).isEqualTo("test.model.Voucher");
        assertThat(captured.packageName()).isEqualTo("test.model");
    }

    @Test
    @DisplayName("Should report only the @Nullable-annotated property as nullable")
    void shouldReportNullabilityFromAnnotation(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + NULLABLE_IMPORTS + NULLABLE_RECORD;

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.nullableProperties()).containsExactly("id");
    }

    @Test
    @DisplayName("Should resolve the @Nullable annotation to its qualified name")
    void shouldResolveNullableAnnotationToQualifiedName(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + NULLABLE_IMPORTS + NULLABLE_RECORD;

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.propertyAnnotationNames()).contains("org.jspecify.annotations.Nullable");
    }

    @Test
    @DisplayName("Should read a single-valued annotation attribute unquoted")
    void shouldReadAnnotationAttributesByName(@TempDir final Path tempDir) throws IOException {

        final String source
            = PACKAGE_LINE + TAGGED_RECORD_HEAD + "    @SuppressWarnings(\"unchecked\")\n" + TAGGED_METHOD_TAIL;

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.suppressWarningsValue()).isEqualTo(UNCHECKED);
    }

    @Test
    @DisplayName("Should read the first element of a multi-valued attribute as a scalar")
    void shouldReadMultiValuedArrayAttribute(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + TAGGED_RECORD_HEAD
            + "    @SuppressWarnings({\"unchecked\", \"rawtypes\"})\n"
            + TAGGED_METHOD_TAIL;

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.suppressWarningsValue()).isEqualTo(UNCHECKED);
    }

    @Test
    @DisplayName("Should report an interface shape and its declared methods")
    void shouldReadInterfaceShapeAndMethods(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE + "public interface Voucher {\n\n    String code();\n}\n";

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.shape()).isEqualTo(SourceShape.INTERFACE);
        assertThat(captured.methodNames()).containsExactly(CODE);
    }

    @Test
    @DisplayName("Should read an interface's state from its accessors")
    void shouldReadInterfacePropertiesFromAccessors(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + NULLABLE_IMPORTS
            + INTERFACE_HEAD
            + "    @Nullable UUID getId();\n\n"
            + GET_CODE
            + "    boolean isActive();\n}\n";

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.propertyNames()).containsExactly("id", CODE, ACTIVE);
        assertThat(captured.nullableProperties()).containsExactly("id");
    }

    @Test
    @DisplayName("Should skip non-accessor, default, and Object methods on an interface")
    void shouldSkipNonAccessorMethodsOnInterface(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + INTERFACE_HEAD
            + GET_CODE
            + "    String describe();\n\n"
            + "    void setCode(String code);\n\n"
            + "    default String getDefaulted() {\n\n        return \"\";\n    }\n\n"
            + "    @Override\n    String toString();\n}\n";

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.propertyNames()).containsExactly(CODE);
    }

    @Test
    @DisplayName("Should read inherited accessors once, most-derived declaration winning")
    void shouldReadInheritedAccessorsWithoutDuplicates(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + "interface Coded {\n\n    String getCode();\n}\n\n"
            + "public interface Voucher extends Coded {\n\n"
            + "    @Override\n    String getCode();\n\n"
            + "    int getAmount();\n}\n";

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.propertyNames()).containsExactly(CODE, "amount");
    }

    @Test
    @DisplayName("Should keep only abstract accessors of an abstract class")
    void shouldReadOnlyAbstractAccessorsOfAbstractClass(@TempDir final Path tempDir) throws IOException {

        final String source = PACKAGE_LINE
            + "public abstract class Voucher {\n\n"
            + "    public abstract String getCode();\n\n"
            + "    public String getComputed() {\n\n        return \"\";\n    }\n}\n";

        final CapturedType captured = SourceModelProbe.capture(tempDir, TYPE_NAME, source);

        assertThat(captured.shape()).isEqualTo(SourceShape.ABSTRACT_CLASS);
        assertThat(captured.propertyNames()).containsExactly(CODE);
    }

    /**
     * How the model names and classifies one declaration.
     *
     * @param shape         the resolved declaration shape
     * @param qualifiedName the resolved qualified name
     * @param packageName   the resolved package name
     */
    record CapturedIdentity(SourceShape shape, String qualifiedName, String packageName) {}

    /**
     * The facts the probe extracted from one compiled type through the neutral
     * model.
     *
     * @param identity                how the declaration is named and
     *                                classified
     * @param propertyNames           the property names, in declaration order
     * @param nullableProperties      the names of properties reported nullable
     * @param methodNames             the non-accessor method names
     * @param suppressWarningsValue   the {@code @SuppressWarnings} value read
     *                                from the first annotated method, or empty
     * @param propertyAnnotationNames the qualified names of every annotation
     *                                written on a property
     */
    record CapturedType(
        CapturedIdentity identity, List<String> propertyNames, List<String> nullableProperties,
        List<String> methodNames, String suppressWarningsValue, List<String> propertyAnnotationNames) {

        /**
         * Creates a captured view with defensive copies.
         *
         * @param identity                the declaration's identity
         * @param propertyNames           the property names in declaration order
         * @param nullableProperties      the nullable property names
         * @param methodNames             the non-accessor method names
         * @param suppressWarningsValue   the read annotation attribute
         * @param propertyAnnotationNames the qualified property-annotation
         *                                names
         */
        CapturedType {

            propertyNames = List.copyOf(propertyNames);
            nullableProperties = List.copyOf(nullableProperties);
            methodNames = List.copyOf(methodNames);
            propertyAnnotationNames = List.copyOf(propertyAnnotationNames);
        }

        /**
         * Returns the resolved declaration shape.
         *
         * @return the shape
         */
        SourceShape shape() {

            return identity.shape();
        }

        /**
         * Returns the resolved qualified name.
         *
         * @return the qualified name
         */
        String qualifiedName() {

            return identity.qualifiedName();
        }

        /**
         * Returns the resolved package name.
         *
         * @return the package name
         */
        String packageName() {

            return identity.packageName();
        }

        /**
         * Captures the neutral model's view of a type.
         *
         * @param  type the type to capture
         * @return      the captured view
         */
        static CapturedType from(final SourceType type) {

            return new CapturedType(new CapturedIdentity(type.shape(), type.qualifiedName(), type.packageName()),
                type.properties().stream().map(SourceProperty::simpleName).toList(),
                type.properties().stream().filter(SourceProperty::isNullable).map(SourceProperty::simpleName).toList(),
                type.methods().stream().map(SourceMethod::simpleName).toList(), readSuppressWarnings(type),
                type.properties()
                    .stream()
                    .flatMap(property -> property.annotations().stream())
                    .map(SourceAnnotation::qualifiedName)
                    .toList());
        }

        private static String readSuppressWarnings(final SourceType type) {

            return type.methods()
                .stream()
                .map(method -> method.annotation("java.lang.SuppressWarnings"))
                .flatMap(Optional::stream)
                .map(annotation -> annotation.stringValue("value").orElse(""))
                .findFirst()
                .orElse("");
        }
    }
}
