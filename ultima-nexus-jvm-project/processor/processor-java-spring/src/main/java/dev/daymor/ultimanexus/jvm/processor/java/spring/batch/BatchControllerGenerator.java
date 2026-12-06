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

import java.util.Locale;
import java.util.Map;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.batch.BatchJobSpec;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits the {@code {Entity}BatchController} — one trigger endpoint per resolved
 * batch job, launching the job through the vendor-neutral {@code BatchJobPort}.
 *
 * <p>
 * The controller hangs off {@code <parentRestPath>/batch}. Each job gets a
 * {@code POST /<jobPath>} endpoint that dispatches through the async responder,
 * so the caller receives {@code 202 Accepted} with a {@code Location} pointing
 * at the job-status resource. A file import stages the multipart upload through
 * the {@code BatchFileResource} bridge and passes the resulting storage key as
 * a job parameter; a file export mints an output key the same way; a database
 * load, messaging drain, or custom job runs with no file parameter. The
 * {@code BatchFileResource} bridge is injected only when a file job is present,
 * so a non-file batch controller carries no storage dependency.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile controller = new BatchControllerGenerator(config).generate();
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchControllerGeneratorConfig
 * @since  0.9.0
 */
public final class BatchControllerGenerator {

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Constructor / field assignment statement. */
    private static final String ASSIGN = "this.$N = $N";

    /** The batch-file-resource bridge field name. */
    private static final String BRIDGE_FIELD = "batchFileResource";

    /** The batch-job-port field name. */
    private static final String BATCH_FIELD = "batchJobPort";

    /** The async-responder field name. */
    private static final String RESPONDER_FIELD = "asyncOperationResponder";

    /** The storage-key job-parameter name shared with the generated file readers / writers. */
    private static final String STORAGE_KEY_PARAM = "ultimaNexus.batch.storageKey";

    /** The file-job poll statement launching a request with a storage-key parameter. */
    private static final String FILE_POLL = "return $N.poll(() -> $N.run($T.of($S, $T.of($S, key))))";

    /** The trigger-method name prefix. */
    private static final String TRIGGER = "trigger";

    /** {@code java.util.Map} — builds the single-parameter job request map literal. */
    private static final ClassName MAP = ClassName.get(Map.class);

    /** The generator configuration. */
    private final BatchControllerGeneratorConfig config;

    /**
     * Creates the generator over its resolved configuration.
     *
     * @param config the batch controller configuration.
     */
    public BatchControllerGenerator(final BatchControllerGeneratorConfig config) {

        this.config = config;
    }

    /**
     * Generates the {@code {Entity}BatchController} Java file.
     *
     * @return the generated controller Java file.
     */
    public JavaFile generate() {

        final String className = config.entitySimpleName() + "BatchController";
        final String basePath = config.parentRestPath() + "/batch";
        final ParameterizedTypeName responseWc = ParameterizedTypeName.get(SpringBatchClassNames.RESPONSE_ENTITY,
            WildcardTypeName.subtypeOf(Object.class));

        final TypeSpec.Builder builder = TypeSpec.classBuilder(className)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(SpringBatchClassNames.REST_CONTROLLER)
            .addAnnotation(
                AnnotationSpec.builder(SpringBatchClassNames.REQUEST_MAPPING).addMember(VALUE, "$S", basePath).build())
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.GENERATED)
                .addMember(VALUE, "$S", config.processorName())
                .build());

        addFieldsAndConstructor(builder);

        for (final BatchJobSpec spec: config.jobs()) {

            addTrigger(builder, spec, responseWc);
        }
        return JavaFile.builder(config.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void addFieldsAndConstructor(final TypeSpec.Builder builder) {

        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);

        if (config.hasFileJob()) {

            builder.addField(FieldSpec
                .builder(SpringBatchClassNames.BATCH_FILE_RESOURCE, BRIDGE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
            constructor.addParameter(ParameterSpec.builder(SpringBatchClassNames.BATCH_FILE_RESOURCE, BRIDGE_FIELD)
                .addModifiers(Modifier.FINAL)
                .build()).addStatement(ASSIGN, BRIDGE_FIELD, BRIDGE_FIELD);
        }
        builder.addField(
            FieldSpec.builder(SpringBatchClassNames.BATCH_JOB_PORT, BATCH_FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        builder.addField(FieldSpec
            .builder(SpringBatchClassNames.ASYNC_OPERATION_RESPONDER, RESPONDER_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build());

        constructor
            .addParameter(ParameterSpec.builder(SpringBatchClassNames.BATCH_JOB_PORT, BATCH_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(SpringBatchClassNames.ASYNC_OPERATION_RESPONDER, RESPONDER_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(ASSIGN, BATCH_FIELD, BATCH_FIELD)
            .addStatement(ASSIGN, RESPONDER_FIELD, RESPONDER_FIELD);
        builder.addMethod(constructor.build());
    }

    private void addTrigger(
        final TypeSpec.Builder builder, final BatchJobSpec spec, final ParameterizedTypeName responseWc) {

        switch (spec.kind()) {

            case FILE_IMPORT -> builder.addMethod(importTrigger(spec, responseWc));
            case FILE_EXPORT -> builder.addMethod(exportTrigger(spec, responseWc));
            default -> builder.addMethod(runTrigger(spec, responseWc));
        }
    }

    private MethodSpec importTrigger(final BatchJobSpec spec, final ParameterizedTypeName responseWc) {

        return triggerMethod(spec, responseWc)
            .addParameter(ParameterSpec.builder(SpringBatchClassNames.MULTIPART_FILE, "file")
                .addAnnotation(SpringBatchClassNames.REQUEST_PART)
                .build())
            .addStatement("final $T key = $N.stage(file)", String.class, BRIDGE_FIELD)
            .addStatement(FILE_POLL, RESPONDER_FIELD, BATCH_FIELD, SpringBatchClassNames.BATCH_JOB_REQUEST, spec.name(),
                MAP, STORAGE_KEY_PARAM)
            .build();
    }

    private MethodSpec exportTrigger(final BatchJobSpec spec, final ParameterizedTypeName responseWc) {

        return triggerMethod(spec, responseWc).addStatement("final $T key = $N.mintKey()", String.class, BRIDGE_FIELD)
            .addStatement(FILE_POLL, RESPONDER_FIELD, BATCH_FIELD, SpringBatchClassNames.BATCH_JOB_REQUEST, spec.name(),
                MAP, STORAGE_KEY_PARAM)
            .build();
    }

    private MethodSpec runTrigger(final BatchJobSpec spec, final ParameterizedTypeName responseWc) {

        return triggerMethod(spec, responseWc)
            .addStatement("return $N.poll(() -> $N.run($T.of($S)))", RESPONDER_FIELD, BATCH_FIELD,
                SpringBatchClassNames.BATCH_JOB_REQUEST, spec.name())
            .build();
    }

    private MethodSpec.Builder triggerMethod(final BatchJobSpec spec, final ParameterizedTypeName responseWc) {

        return MethodSpec.methodBuilder(triggerMethodName(spec))
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(SpringBatchClassNames.POST_MAPPING)
                .addMember(VALUE, "$S", "/" + triggerPath(spec))
                .build())
            .returns(responseWc);
    }

    private static String triggerMethodName(final BatchJobSpec spec) {

        return TRIGGER + spec.name();
    }

    private static String triggerPath(final BatchJobSpec spec) {

        return spec.name().toLowerCase(Locale.ROOT);
    }
}
