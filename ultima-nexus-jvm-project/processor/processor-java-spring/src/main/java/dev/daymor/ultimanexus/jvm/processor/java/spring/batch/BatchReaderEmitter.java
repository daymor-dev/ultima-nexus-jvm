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

package dev.daymor.ultimanexus.jvm.processor.java.spring.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.annotation.BatchFormat;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchJobConfigGenerator.ItemTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.batch.BatchJobGeneratorConfig.BatchColumn;

/**
 * Emits the reader — and, for a file export, the writer — bean of a generated
 * batch step, choosing the concrete Spring Batch item implementation per
 * {@link dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind}.
 *
 * <p>
 * A file import reads a delimited CSV or a JSON array through a step-scoped
 * {@code FlatFileItemReader} / {@code JsonItemReader} bound to a resource the
 * {@code BatchFileResource} bridge stages from the storage key job parameter; a
 * file export pages the entity's datastore through a generated
 * {@code ItemReader} and writes the same two formats to a staged writable
 * resource. A database load pages a source SQL query through a
 * {@code JdbcPagingItemReader} whose rows map onto the request DTO. A messaging
 * drain reads a Kafka topic or a JMS queue through the
 * {@link BatchDrainReaderEmitter}. A custom job reads through its
 * application-supplied reader bean, which the step receives directly, so no
 * reader is emitted for it. Every reader / writer the emitter produces feeds the
 * shared chunk step the {@link BatchJobConfigGenerator} builds around it.
 * </p>
 *
 * {@snippet :
 * new BatchReaderEmitter(config).appendReader(builder, spec, types);
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJobConfigGenerator
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
final class BatchReaderEmitter {

    /** The reader bean / parameter name suffix. */
    private static final String READER = "Reader";

    /** The writer bean / parameter name suffix. */
    private static final String WRITER = "Writer";

    /** The staged-resource local variable name. */
    private static final String RESOURCE = "resource";

    /** The service bean parameter name backing the export paging reader. */
    private static final String SERVICE = "service";

    /** The batch-file-resource bridge parameter name. */
    private static final String RESOURCE_BRIDGE = "batchFileResource";

    /** The storage-key parameter name late-bound from a job parameter. */
    private static final String STORAGE_KEY = "storageKey";

    /** The {@code @Value} SpEL binding the storage key from a job parameter. */
    private static final String STORAGE_KEY_BINDING = "#{jobParameters['ultimaNexus.batch.storageKey']}";

    /** The data-source bean parameter name backing a database-load reader. */
    private static final String DATA_SOURCE = "dataSource";

    /** The paging-reader field / parameter name. */
    private static final String PAGE_SIZE = "pageSize";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The builder-open code fragment shared by the delimited file readers / writers and the JDBC reader. */
    private static final String BUILDER_OPEN = "return new $T<$T>().name($S)\n";

    /** The resource-binding code fragment shared by the delimited file reader / writer. */
    private static final String RESOURCE_LINE = "    .resource($N)\n";

    /** The delimited-names code fragment shared by the delimited file reader / writer. */
    private static final String DELIMITED_NAMES_LINE = "    .delimited().names($L)\n";

    /** The builder-close code fragment shared by every multi-line builder chain. */
    private static final String BUILDER_CLOSE = "    .build()";

    /** The field-assignment statement shared by the export paging reader's constructor. */
    private static final String FIELD_ASSIGN = "this.$N = $N";

    /** {@code java.math.BigDecimal} — read from the {@code FieldSet} with {@code readBigDecimal}. */
    private static final ClassName BIG_DECIMAL = ClassName.get("java.math", "BigDecimal");

    /** Maps a scalar column type to the {@code FieldSet} read method that binds it; string is the default. */
    private static final Map<TypeName, String> FIELD_SET_READ_METHODS = fieldSetReadMethods();

    /** The generator configuration. */
    private final BatchJobGeneratorConfig config;

    /**
     * Creates the emitter over its resolved configuration.
     *
     * @param config the batch-job configuration.
     */
    BatchReaderEmitter(final BatchJobGeneratorConfig config) {

        this.config = config;
    }

    /**
     * Appends the reader bean — and, for a file export, its nested paging
     * reader class — of a job spec to the configuration builder.
     *
     * @param builder the configuration type builder.
     * @param spec    the job spec.
     * @param types   the chunk step's item types.
     */
    void appendReader(final TypeSpec.Builder builder, final BatchJobSpec spec, final ItemTypes types) {

        switch (spec.kind()) {

            case FILE_IMPORT -> builder.addMethod(fileImportReader(spec, types));
            case FILE_EXPORT -> appendExportReader(builder, spec, types);
            case DB_LOAD -> builder.addMethod(dbLoadReader(spec, types));
            case MSG_DRAIN -> builder.addMethod(BatchDrainReaderEmitter.reader(spec, types.in()));
            default -> throw new IllegalStateException("Unsupported batch job kind: " + spec.kind());
        }
    }

    /**
     * Builds the file-export writer bean for a job spec.
     *
     * @param  spec  the file-export job spec.
     * @param  types the chunk step's item types.
     * @return       the writer bean method.
     */
    MethodSpec exportWriter(final BatchJobSpec spec, final ItemTypes types) {

        final boolean json = spec.format() == BatchFormat.JSON;
        final ClassName concreteType = concreteWriterType(json);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(spec.name() + WRITER)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .addAnnotation(SpringBatchClassNames.STEP_SCOPE)
            .returns(ParameterizedTypeName.get(concreteType, types.out()))
            .addParameter(SpringBatchClassNames.BATCH_FILE_RESOURCE, RESOURCE_BRIDGE, Modifier.FINAL)
            .addParameter(storageKeyParameter())
            .addStatement("final $T $N = $N.writable($N)", SpringBatchClassNames.WRITABLE_RESOURCE, RESOURCE,
                RESOURCE_BRIDGE, STORAGE_KEY);

        if (json) {

            method.addStatement("return new $T<$T>().name($S).jsonObjectMarshaller(new $T<>()).resource($N).build()",
                SpringBatchClassNames.JSON_FILE_ITEM_WRITER_BUILDER, types.out(), spec.name() + WRITER,
                SpringBatchClassNames.JACKSON_JSON_OBJECT_MARSHALLER, RESOURCE);
            return method.build();
        }
        method
            .addCode(BUILDER_OPEN, SpringBatchClassNames.FLAT_FILE_ITEM_WRITER_BUILDER, types.out(),
                spec.name() + WRITER)
            .addCode(RESOURCE_LINE, RESOURCE)
            .addCode(DELIMITED_NAMES_LINE, columnLiterals())
            .addCode("    .headerCallback(headerWriter -> headerWriter.write($S))\n", columnHeader())
            .addStatement(BUILDER_CLOSE);
        return method.build();
    }

    private MethodSpec fileImportReader(final BatchJobSpec spec, final ItemTypes types) {

        final boolean json = spec.format() == BatchFormat.JSON;
        final ClassName concreteType = concreteReaderType(json);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(spec.name() + READER)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .addAnnotation(SpringBatchClassNames.STEP_SCOPE)
            .returns(ParameterizedTypeName.get(concreteType, types.in()))
            .addParameter(SpringBatchClassNames.BATCH_FILE_RESOURCE, RESOURCE_BRIDGE, Modifier.FINAL)
            .addParameter(storageKeyParameter())
            .addStatement("final $T $N = $N.readable($N)", SpringBatchClassNames.RESOURCE, RESOURCE, RESOURCE_BRIDGE,
                STORAGE_KEY);

        if (json) {

            method.addStatement(
                "return new $T<$T>().name($S).jsonObjectReader(new $T<>($T.class)).resource($N).build()",
                SpringBatchClassNames.JSON_ITEM_READER_BUILDER, types.in(), spec.name() + READER,
                SpringBatchClassNames.JACKSON_JSON_OBJECT_READER, types.in(), RESOURCE);
            return method.build();
        }
        method
            .addCode(BUILDER_OPEN, SpringBatchClassNames.FLAT_FILE_ITEM_READER_BUILDER, types.in(),
                spec.name() + READER)
            .addCode(RESOURCE_LINE, RESOURCE)
            .addCode("    .linesToSkip(1)\n")
            .addCode(DELIMITED_NAMES_LINE, columnLiterals())
            .addCode("    .fieldSetMapper(fieldSet -> new $T($L))\n", types.in(), importConstructorArgs())
            .addStatement(BUILDER_CLOSE);
        return method.build();
    }

    private CodeBlock importConstructorArgs() {

        final List<CodeBlock> args = new ArrayList<>(config.csvColumns().size() + 1);
        args.add(CodeBlock.of("null"));

        for (final BatchColumn column: config.csvColumns()) {

            args.add(fieldSetRead(column));
        }
        return CodeBlock.join(args, ", ");
    }

    private static CodeBlock fieldSetRead(final BatchColumn column) {

        return CodeBlock.of("fieldSet.$L($S)", FIELD_SET_READ_METHODS.getOrDefault(column.type(), "readString"),
            column.name());
    }

    private static Map<TypeName, String> fieldSetReadMethods() {

        final Map<TypeName, String> methods = new LinkedHashMap<>();
        putBoth(methods, TypeName.INT, "readInt");
        putBoth(methods, TypeName.LONG, "readLong");
        putBoth(methods, TypeName.DOUBLE, "readDouble");
        putBoth(methods, TypeName.BOOLEAN, "readBoolean");
        methods.put(BIG_DECIMAL, "readBigDecimal");
        return Collections.unmodifiableMap(methods);
    }

    private static void putBoth(final Map<TypeName, String> methods, final TypeName primitive, final String method) {

        methods.put(primitive, method);
        methods.put(primitive.box(), method);
    }

    private void appendExportReader(final TypeSpec.Builder builder, final BatchJobSpec spec, final ItemTypes types) {

        builder.addType(exportReaderClass(spec, types));
        builder.addMethod(readerMethod(spec, types.in()).addParameter(config.serviceType(), SERVICE, Modifier.FINAL)
            .addStatement("return new $L($N, $L)", exportReaderClassName(spec), SERVICE, spec.chunkSize())
            .build());
    }

    private TypeSpec exportReaderClass(final BatchJobSpec spec, final ItemTypes types) {

        final TypeName model = types.in();
        final ParameterizedTypeName iteratorType = ParameterizedTypeName.get(ClassName.get(Iterator.class), model);
        final ParameterizedTypeName readerInterface
            = ParameterizedTypeName.get(SpringBatchClassNames.ITEM_READER, model);

        return TypeSpec.classBuilder(exportReaderClassName(spec))
            .addModifiers(Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .addSuperinterface(readerInterface)
            .addField(config.serviceType(), SERVICE, Modifier.PRIVATE, Modifier.FINAL)
            .addField(TypeName.INT, PAGE_SIZE, Modifier.PRIVATE, Modifier.FINAL)
            .addField(iteratorType, "current", Modifier.PRIVATE)
            // Pages are 1-based; a long field would otherwise start at 0 and the first read would be rejected.
            .addField(FieldSpec.builder(TypeName.LONG, "page", Modifier.PRIVATE)
                .initializer("$T.FIRST_PAGE", SpringClassNames.FRAMEWORK_PAGE_REQUEST)
                .build())
            .addMethod(MethodSpec.constructorBuilder()
                .addParameter(config.serviceType(), SERVICE, Modifier.FINAL)
                .addParameter(TypeName.INT, PAGE_SIZE, Modifier.FINAL)
                .addStatement(FIELD_ASSIGN, SERVICE, SERVICE)
                .addStatement(FIELD_ASSIGN, PAGE_SIZE, PAGE_SIZE)
                .build())
            .addMethod(exportReadMethod(model))
            .build();
    }

    private MethodSpec exportReadMethod(final TypeName model) {

        final ParameterizedTypeName pageType = ParameterizedTypeName.get(SpringClassNames.FRAMEWORK_PAGE, model);
        final ParameterizedTypeName queryType = ParameterizedTypeName.get(SpringClassNames.FIND_ALL_QUERY, model);

        return MethodSpec.methodBuilder("read")
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(model)
            .beginControlFlow("if (current == null || !current.hasNext())")
            .addStatement("final $T query = $T.of($T.ofPage(page++, $N, false), $T.unsorted())", queryType,
                SpringClassNames.FIND_ALL_QUERY, SpringClassNames.FRAMEWORK_PAGE_REQUEST, PAGE_SIZE,
                SpringClassNames.FRAMEWORK_ORDER)
            .addStatement("final $T resultPage = $N.findAll(query)", pageType, SERVICE)
            .addStatement("current = resultPage.content().iterator()")
            .endControlFlow()
            .addStatement("return current.hasNext() ? current.next() : null")
            .build();
    }

    private MethodSpec dbLoadReader(final BatchJobSpec spec, final ItemTypes types) {

        // JdbcPagingItemReaderBuilder.build() resolves the database's paging dialect from the data source and
        // declares the checked Exception that lookup can raise; a @Bean method may propagate it to the context.
        return readerMethod(spec, types.in()).addException(Exception.class)
            .addParameter(SpringBatchClassNames.DATA_SOURCE, DATA_SOURCE, Modifier.FINAL)
            .addCode(BUILDER_OPEN, SpringBatchClassNames.JDBC_PAGING_ITEM_READER_BUILDER, types.in(),
                spec.name() + READER)
            .addCode("    .dataSource($N)\n", DATA_SOURCE)
            .addCode("    .selectClause($S)\n", "SELECT *")
            .addCode("    .fromClause($S)\n", "(" + spec.query() + ") batch_src")
            .addCode("    .sortKeys($T.of($S, $T.ASCENDING))\n", ClassName.get(Map.class), spec.sortKey(),
                SpringBatchClassNames.BATCH_DB_ORDER)
            .addCode("    .dataRowMapper($T.class)\n", types.in())
            .addCode("    .pageSize($L)\n", spec.chunkSize())
            .addStatement(BUILDER_CLOSE)
            .build();
    }

    private MethodSpec.Builder readerMethod(final BatchJobSpec spec, final TypeName in) {

        return MethodSpec.methodBuilder(spec.name() + READER)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .returns(ParameterizedTypeName.get(SpringBatchClassNames.ITEM_READER, in));
    }

    private static ClassName concreteReaderType(final boolean json) {

        if (json) {

            return SpringBatchClassNames.JSON_ITEM_READER;
        }
        return SpringBatchClassNames.FLAT_FILE_ITEM_READER;
    }

    private static ClassName concreteWriterType(final boolean json) {

        if (json) {

            return SpringBatchClassNames.JSON_FILE_ITEM_WRITER;
        }
        return SpringBatchClassNames.FLAT_FILE_ITEM_WRITER;
    }

    private ParameterSpec storageKeyParameter() {

        return ParameterSpec.builder(ClassName.get(String.class), STORAGE_KEY, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(SpringBatchClassNames.VALUE).addMember(VALUE, "$S", STORAGE_KEY_BINDING).build())
            .build();
    }

    private CodeBlock columnLiterals() {

        final List<CodeBlock> literals = new ArrayList<>(config.csvColumns().size());

        for (final BatchColumn column: config.csvColumns()) {

            literals.add(CodeBlock.of("$S", column.name()));
        }
        return CodeBlock.join(literals, ", ");
    }

    private String columnHeader() {

        final List<String> names = new ArrayList<>(config.csvColumns().size());

        for (final BatchColumn column: config.csvColumns()) {

            names.add(column.name());
        }
        return String.join(",", names);
    }

    private static String exportReaderClassName(final BatchJobSpec spec) {

        return spec.name() + "PagingReader";
    }
}
