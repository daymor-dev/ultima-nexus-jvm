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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.AttachmentFields;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DerivationJobGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.DerivationStatusEndpoint;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.FileControllerGeneratorConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.SpringFileClassNames;

/**
 * Adds to a reactive attachment controller the read reporting on an attachment derived in the background.
 *
 * <p>
 * The WebFlux peer of {@link DerivationStatusEndpoint}: {@code GET …/{id}/<name>/derivation} answers where the
 * newest derivation scheduled for the owner stands, read from the reactive job queue, and {@code 404} when
 * none is recorded.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveDerivationStatusEndpoint.appendTo(controller, constructor, config);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveDerivationJobGenerator
 * @since  0.9.0
 */
final class ReactiveDerivationStatusEndpoint {

    /** The owner id path variable name. */
    private static final String ID_PARAM = "id";

    private ReactiveDerivationStatusEndpoint() {

        // Not instantiable
    }

    /**
     * Injects the reactive job queue and adds the status endpoint to a reactive attachment controller.
     *
     * @param builder     the controller being generated.
     * @param constructor the controller's constructor, still open for parameters.
     * @param config      the derived attachment's storage and naming configuration.
     */
    static void appendTo(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructor,
        final FileControllerGeneratorConfig config) {

        AttachmentFields.inject(builder, constructor, SpringFileClassNames.REACTIVE_JOB_QUEUE_PORT,
            DerivationStatusEndpoint.JOB_QUEUE_FIELD);
        builder.addMethod(MethodSpec.methodBuilder(DerivationStatusEndpoint.METHOD)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(AnnotationSpec.builder(ReactiveFileClassNames.GET_MAPPING)
                .addMember("value", "$S", DerivationStatusEndpoint.PATH)
                .build())
            .returns(ReactiveAttachmentTypes.monoOf(SpringFileClassNames.JOB_STATUS))
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(ReactiveFileClassNames.PATH_VARIABLE)
                .build())
            .addStatement(
                "return $T.$N($N.jobs($T.$N, $N.toString()))\n    .next()\n    .map($T::of)\n"
                    + "    .switchIfEmpty($T.error(new $T($T.NOT_FOUND)))",
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.TO_FLUX, DerivationStatusEndpoint.JOB_QUEUE_FIELD,
                DerivationStatusEndpoint.handlerOf(config), DerivationJobGenerator.KIND_CONSTANT, ID_PARAM,
                SpringFileClassNames.JOB_STATUS, ReactorClassNames.MONO,
                ReactiveFileClassNames.RESPONSE_STATUS_EXCEPTION, ReactiveFileClassNames.HTTP_STATUS)
            .build());
    }
}
