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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind;
import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits the {@code {Entity}BatchJob} {@code @Configuration} carrying a Spring
 * Batch job, step, reader, processor, and writer bean set for every resolved
 * {@link BatchJobSpec} of an entity.
 *
 * <p>
 * The reader is chosen per {@link dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobKind}
 * — a flat-file / JSON reader for a file import, the datastore for a file
 * export, a paging JDBC reader for a database load, a Kafka / JMS reader for a
 * messaging drain. The processor maps between the entity's request / response
 * DTO and its domain model (skipped when the DTO topology collapses onto the
 * domain), and the writer saves through the entity's service or writes a file.
 * A custom job emits no reader, processor or writer of its own: its step
 * receives the application-supplied beans by the names the annotation gives,
 * each typed on the entity's domain model. Every job is
 * built with the Spring Batch 6 chunk model and registered under the spec's job
 * name, which the generated batch controller launches by name through the
 * source-agnostic batch port.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile config = new BatchJobConfigGenerator(config).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJobGeneratorConfig
 * @since  0.9.0
 */
public final class BatchJobConfigGenerator {

    /** The job-repository bean parameter name. */
    private static final String JOB_REPOSITORY = "jobRepository";

    /** The transaction-manager bean parameter name. */
    private static final String TX_MANAGER = "transactionManager";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The mapper bean-parameter name. */
    private static final String MAPPER = "mapper";

    /** The reader bean-name suffix. */
    private static final String READER_SUFFIX = "Reader";

    /** The processor bean-name suffix. */
    private static final String PROCESSOR_SUFFIX = "Processor";

    /** The writer bean-name suffix. */
    private static final String WRITER_SUFFIX = "Writer";

    /** The generator configuration. */
    private final BatchJobGeneratorConfig config;

    /** The per-kind reader / export-writer emitter. */
    private final BatchReaderEmitter readerEmitter;

    /**
     * Creates the generator over its resolved configuration.
     *
     * @param config the batch-job configuration.
     */
    public BatchJobConfigGenerator(final BatchJobGeneratorConfig config) {

        this.config = config;
        this.readerEmitter = new BatchReaderEmitter(config);
    }

    /**
     * Generates the {@code {Entity}BatchJob} configuration Java file.
     *
     * @return the generated configuration Java file.
     */
    public JavaFile generate() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder(config.entitySimpleName() + "BatchJob")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.CONFIGURATION)
            .addAnnotation(SpringBatchClassNames.ENABLE_BATCH_PROCESSING)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build());

        for (final BatchJobSpec spec: config.jobs()) {

            appendJob(builder, spec);
        }
        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void appendJob(final TypeSpec.Builder builder, final BatchJobSpec spec) {

        final ItemTypes types = itemTypes(spec);
        builder.addMethod(jobBean(spec));
        builder.addMethod(stepBean(spec, types));

        if (isCustom(spec)) {

            return;
        }
        readerEmitter.appendReader(builder, spec, types);

        if (needsProcessor(spec, types)) {

            builder.addMethod(processorBean(spec, types));
        }
        builder.addMethod(writerBean(spec, types));
    }

    private MethodSpec jobBean(final BatchJobSpec spec) {

        return MethodSpec.methodBuilder(spec.name())
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .returns(SpringBatchClassNames.JOB)
            .addParameter(SpringBatchClassNames.JOB_REPOSITORY, JOB_REPOSITORY, Modifier.FINAL)
            .addParameter(SpringBatchClassNames.STEP, stepName(spec), Modifier.FINAL)
            .addStatement("return new $T($S, $N).start($N).build()", SpringBatchClassNames.JOB_BUILDER, spec.name(),
                JOB_REPOSITORY, stepName(spec))
            .build();
    }

    private MethodSpec stepBean(final BatchJobSpec spec, final ItemTypes types) {

        final ParameterizedTypeName readerType
            = ParameterizedTypeName.get(SpringBatchClassNames.ITEM_READER, types.in());
        final ParameterizedTypeName writerType
            = ParameterizedTypeName.get(SpringBatchClassNames.ITEM_WRITER, types.out());
        final String readerParam = spec.name() + READER_SUFFIX;
        final String writerParam = spec.name() + WRITER_SUFFIX;
        final String processorParam = spec.name() + PROCESSOR_SUFFIX;

        final MethodSpec.Builder method = MethodSpec.methodBuilder(stepName(spec))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .returns(SpringBatchClassNames.STEP)
            .addParameter(SpringBatchClassNames.JOB_REPOSITORY, JOB_REPOSITORY, Modifier.FINAL)
            .addParameter(SpringBatchClassNames.TRANSACTION_MANAGER, TX_MANAGER, Modifier.FINAL)
            .addParameter(stepParameter(spec, readerType, readerParam, spec.readerBean()))
            .addParameter(stepParameter(spec, writerType, writerParam, spec.writerBean()));

        final boolean withProcessor = needsProcessor(spec, types);

        if (withProcessor) {

            method.addParameter(stepParameter(spec,
                ParameterizedTypeName.get(SpringBatchClassNames.ITEM_PROCESSOR, types.in(), types.out()),
                processorParam, spec.processorBean()));
        }
        method.addCode("return new $T($S, $N)\n", SpringBatchClassNames.STEP_BUILDER, spec.name(), JOB_REPOSITORY)
            .addCode("    .<$T, $T>chunk($L)\n", types.in(), types.out(), spec.chunkSize())
            .addCode("    .transactionManager($N)\n", TX_MANAGER)
            .addCode("    .reader($N)\n", readerParam);

        if (withProcessor) {

            method.addCode("    .processor($N)\n", processorParam);
        }
        method.addCode("    .writer($N)\n", writerParam).addStatement("    .build()");
        return method.build();
    }

    // A custom job's collaborators are application beans, so the step names them explicitly rather than
    // receiving the generated beans that share the parameter's name.
    private static ParameterSpec stepParameter(
        final BatchJobSpec spec, final TypeName type, final String name, final String customBean) {

        final ParameterSpec.Builder parameter = ParameterSpec.builder(type, name, Modifier.FINAL);

        if (isCustom(spec)) {

            parameter.addAnnotation(
                AnnotationSpec.builder(SpringBatchClassNames.QUALIFIER).addMember(VALUE, "$S", customBean).build());
        }
        return parameter.build();
    }

    private MethodSpec processorBean(final BatchJobSpec spec, final ItemTypes types) {

        final ParameterizedTypeName processorType
            = ParameterizedTypeName.get(SpringBatchClassNames.ITEM_PROCESSOR, types.in(), types.out());
        final MethodSpec.Builder method = MethodSpec.methodBuilder(processorName(spec))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .returns(processorType);

        if (isExport(spec)) {

            method.addParameter(config.mapperType(), MAPPER, Modifier.FINAL)
                .addStatement("return model -> mapper.$N(model)", config.responseMapperMethod());
        } else {

            method.addParameter(config.mapperType(), MAPPER, Modifier.FINAL)
                .addStatement("return request -> mapper.toDomain(request)");
        }
        return method.build();
    }

    private MethodSpec writerBean(final BatchJobSpec spec, final ItemTypes types) {

        if (isExport(spec)) {

            return readerEmitter.exportWriter(spec, types);
        }
        final ParameterizedTypeName writerType
            = ParameterizedTypeName.get(SpringBatchClassNames.ITEM_WRITER, types.out());
        return MethodSpec.methodBuilder(spec.name() + WRITER_SUFFIX)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.BEAN)
            .returns(writerType)
            .addParameter(config.serviceType(), "service", Modifier.FINAL)
            .addStatement("return chunk -> chunk.getItems().forEach(service::save)")
            .build();
    }

    private boolean needsProcessor(final BatchJobSpec spec, final ItemTypes types) {

        if (isCustom(spec)) {

            return !spec.processorBean().isEmpty();
        }
        return !types.in().equals(types.out());
    }

    private static boolean isCustom(final BatchJobSpec spec) {

        return spec.kind() == BatchJobKind.CUSTOM;
    }

    private boolean isExport(final BatchJobSpec spec) {

        return spec.kind() == BatchJobKind.FILE_EXPORT;
    }

    private ItemTypes itemTypes(final BatchJobSpec spec) {

        if (isCustom(spec)) {

            return new ItemTypes(config.domainType(), config.domainType());
        }

        if (isExport(spec)) {

            return new ItemTypes(config.domainType(), exportOutType());
        }
        return new ItemTypes(importInType(), config.domainType());
    }

    private TypeName exportOutType() {

        if (config.sameTopology()) {

            return config.domainType();
        }
        return config.responseType();
    }

    private TypeName importInType() {

        if (config.sameTopology()) {

            return config.domainType();
        }
        return config.requestType();
    }

    private static String stepName(final BatchJobSpec spec) {

        return spec.name() + "Step";
    }

    private static String processorName(final BatchJobSpec spec) {

        return spec.name() + PROCESSOR_SUFFIX;
    }

    /**
     * The chunk step's input and output item types.
     *
     * @param in  the reader's item type.
     * @param out the writer's item type.
     */
    record ItemTypes(TypeName in, TypeName out) {}
}
