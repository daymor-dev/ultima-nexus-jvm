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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchConfig;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SampleValues;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * Contributes the template-method overrides the batch functional-test mixins
 * need. The {@code FTBatchImportExportTest} mixin gets the import / export job
 * path segments and a CSV payload synthesised from the entity's scalar columns
 * in the same declaration order the batch reader maps. The load, drain and
 * custom-job mixins get their job's path segment; the drain mixin also gets the
 * JSON payload of one message and a publisher sending it to the drained Kafka
 * topic through the application's {@code KafkaTemplate}.
 *
 * <p>
 * The header row derives from the entity's scalar properties (skipping
 * relationship and embeddable columns, exactly as the generated CSV reader does),
 * and each of the two data rows carries a type-appropriate sample cell per
 * column. The imported-row marker is the first data row's first string cell,
 * which the CRUD list endpoint echoes back once the import commits.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BatchAccessMethods {

    /** The number of data rows the synthesised CSV carries. */
    private static final int ROW_COUNT = 2;

    /** The field holding the template that publishes the drained messages. */
    private static final String KAFKA_TEMPLATE_FIELD = "kafkaTemplate";

    /** The payload parameter of the drain publisher. */
    private static final String PAYLOAD = "payload";

    /** The {@code java.math} package. */
    private static final String JAVA_MATH = "java.math";

    /** Integral numeric types (boxed and primitive) rendered as a bare integer cell. */
    private static final Set<TypeName> INTEGRAL_TYPES = Set.of(TypeName.INT, TypeName.LONG, TypeName.SHORT,
        TypeName.BYTE, ClassName.get(Integer.class), ClassName.get(Long.class), ClassName.get(Short.class),
        ClassName.get(Byte.class), ClassName.get(JAVA_MATH, "BigInteger"));

    /** Floating-point numeric types (boxed and primitive) rendered as a decimal cell. */
    private static final Set<TypeName> DECIMAL_TYPES = Set.of(TypeName.DOUBLE, TypeName.FLOAT,
        ClassName.get(Double.class), ClassName.get(Float.class), ClassName.get(JAVA_MATH, "BigDecimal"));

    /** Boolean types (boxed and primitive) rendered as a {@code true} / {@code false} cell. */
    private static final Set<TypeName> BOOLEAN_TYPES = Set.of(TypeName.BOOLEAN, ClassName.get(Boolean.class));

    private BatchAccessMethods() {

        // Not instantiable
    }

    /**
     * Adds the accessors of every batch suite that applies to the FT builder.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     * @param batch       the resolved batch configuration
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags,
        final BatchConfig batch) {

        if (FtMixinGates.batchApplies(metadata, flags, batch)) {

            addFileMethods(typeBuilder, metadata, batch);
        }
        final boolean load = FtMixinGates.batchLoadApplies(metadata, flags, batch);

        if (load) {

            typeBuilder
                .addMethod(FtOverrideMethods.stringReturn("getLoadJobPath", jobPath(batch, BatchJobKind.DB_LOAD)));
        }
        final boolean drain = FtMixinGates.batchDrainApplies(metadata, flags, batch);

        if (drain) {

            FtMixinGates.kafkaDrain(batch).ifPresent(job -> addDrainMethods(typeBuilder, metadata, job));
        }

        if ((load || drain) && !FtOverrideMethods.declares(typeBuilder, FtOverrideMethods.STORED_COUNT_PATH_HOOK)) {

            typeBuilder.addMethod(FtOverrideMethods.storedCountPath(flags));
        }

        if (FtMixinGates.batchCustomJobApplies(metadata, batch)) {

            typeBuilder
                .addMethod(FtOverrideMethods.stringReturn("getCustomJobPath", jobPath(batch, BatchJobKind.CUSTOM)));
        }
    }

    private static void addFileMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final BatchConfig batch) {

        final List<Column> columns = csvColumns(metadata);

        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("getImportJobPath", jobPath(batch, BatchJobKind.FILE_IMPORT)));
        typeBuilder
            .addMethod(FtOverrideMethods.stringReturn("getExportJobPath", jobPath(batch, BatchJobKind.FILE_EXPORT)));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getBatchCsvBody", csvBody(columns)));
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getImportedRowMarker", marker(columns)));
    }

    private static void addDrainMethods(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final BatchJobSpec drain) {

        final ClassName string = ClassName.get(String.class);

        typeBuilder.addField(
            FieldSpec
                .builder(ParameterizedTypeName.get(BatchTestClassNames.KAFKA_TEMPLATE, string, string),
                    KAFKA_TEMPLATE_FIELD, Modifier.PRIVATE)
                .addAnnotation(SpringTestClassNames.AUTOWIRED)
                .build());
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getDrainJobPath", jobPath(drain)));
        final String messageBody = FtRequestBodyEmitter.bodyObject(metadata, false);
        typeBuilder.addMethod(FtOverrideMethods.stringReturn("getDrainMessageBody", messageBody));
        typeBuilder.addMethod(MethodSpec.methodBuilder("publishDrainMessage")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(string, PAYLOAD, Modifier.FINAL)
            .addStatement("$N.send($S, $N).join()", KAFKA_TEMPLATE_FIELD, drain.destination(), PAYLOAD)
            .build());
    }

    private static String jobPath(final BatchJobSpec job) {

        return job.name().toLowerCase(Locale.ROOT);
    }

    private static String jobPath(final BatchConfig batch, final BatchJobKind kind) {

        return batch.jobs()
            .stream()
            .filter(job -> job.kind() == kind)
            .map(BatchAccessMethods::jobPath)
            .findFirst()
            .orElse("");
    }

    private static List<Column> csvColumns(final EntityMetadata metadata) {

        final List<Column> columns = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() || property.isEmbeddable() || property.isAutoEmbeddable()) {

                continue;
            }
            columns.add(new Column(property.fieldName(), kindOf(property.type())));
        }
        return columns;
    }

    private static CellKind kindOf(final TypeName type) {

        final CellKind kind;

        if (ClassName.get(String.class).equals(type)) {

            kind = CellKind.STRING;
        } else if (INTEGRAL_TYPES.contains(type)) {

            kind = CellKind.INTEGRAL;
        } else if (DECIMAL_TYPES.contains(type)) {

            kind = CellKind.DECIMAL;
        } else if (BOOLEAN_TYPES.contains(type)) {

            kind = CellKind.BOOLEAN;
        } else {

            kind = CellKind.OTHER;
        }
        return kind;
    }

    private static String cell(final Column column, final int row) {

        return switch (column.kind()) {

            case STRING -> SampleValues.forStringField(column.name()) + "-" + row;
            case INTEGRAL -> Integer.toString(row);
            case DECIMAL -> row + ".0";
            case BOOLEAN -> Boolean.toString(row % 2 == 0);
            case OTHER -> "";
        };
    }

    private static String rowLine(final List<Column> columns, final int row) {

        return columns.stream().map(column -> cell(column, row)).collect(Collectors.joining(","));
    }

    private static String csvBody(final List<Column> columns) {

        final String header = columns.stream().map(Column::name).collect(Collectors.joining(","));

        return IntStream.rangeClosed(1, ROW_COUNT)
            .mapToObj(row -> rowLine(columns, row))
            .collect(Collectors.joining("\n", header + "\n", ""));
    }

    /**
     * Returns the value the first data row's first {@code String} cell carries, so
     * the suite can confirm the import landed by finding it in the list response.
     *
     * <p>
     * The suite matches this as a substring, so an empty marker would match any
     * response and assert nothing. {@link #hasStringColumn(EntityMetadata)} gates
     * the suite on a {@code String} column existing, making the empty case
     * unreachable.
     * </p>
     *
     * @param  columns the synthesised CSV columns
     * @return         the first row's first {@code String} cell
     */
    private static String marker(final List<Column> columns) {

        return columns.stream()
            .filter(column -> column.kind() == CellKind.STRING)
            .map(column -> cell(column, 1))
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("the batch suite requires a String column to assert on"));
    }

    /**
     * Returns whether the entity carries a {@code String} scalar the imported-row
     * assertion can match on.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when a {@code String} column is present
     */
    static boolean hasStringColumn(final EntityMetadata metadata) {

        return csvColumns(metadata).stream().anyMatch(column -> column.kind() == CellKind.STRING);
    }

    /** The classification of a CSV column, driving its cell synthesis. */
    private enum CellKind {

        /** A {@code String} column. */
        STRING,

        /** An integral numeric column. */
        INTEGRAL,

        /** A floating-point numeric column. */
        DECIMAL,

        /** A boolean column. */
        BOOLEAN,

        /** A column the generator cannot sample (enum, temporal, UUID, nested). */
        OTHER
    }

    /**
     * A synthesised CSV column: the wire field name and its cell classification.
     *
     * @param name the CSV column name (the entity field name)
     * @param kind the column's cell classification
     */
    private record Column(String name, CellKind kind) {

    }
}
