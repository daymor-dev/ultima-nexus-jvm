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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

/**
 * Adds to a blocking attachment controller the read reporting on an attachment derived in the background.
 *
 * <p>
 * {@code GET …/{id}/<name>/derivation} answers where the newest derivation scheduled for the owner stands —
 * its state, attempts and last error, as a {@code JobStatus} — and {@code 404} when none was ever scheduled
 * or its record was purged. The newest is the one that matters: every upload of the source schedules one, and
 * a newer one replaces the older ones still waiting. The job itself — its identifier, key and payload — is
 * never exposed.
 * </p>
 *
 * {@snippet :
 *
 * DerivationStatusEndpoint.appendTo(controller, constructor, config);
 * }
 *
 * @author Malcolm Rozé
 * @see    DerivationJobGenerator
 * @since  0.9.0
 */
public final class DerivationStatusEndpoint {

    /** The path segment the derivation's status is read at, under the derived attachment's own. */
    public static final String PATH = "/derivation";

    /** The field holding the job queue the status is read from. */
    public static final String JOB_QUEUE_FIELD = "jobQueue";

    /** The generated endpoint method's name. */
    public static final String METHOD = "derivation";

    /** The owner id path variable name. */
    private static final String ID_PARAM = "id";

    private DerivationStatusEndpoint() {

        // Not instantiable
    }

    /**
     * Injects the job queue and adds the status endpoint to a blocking attachment controller.
     *
     * @param builder     the controller being generated.
     * @param constructor the controller's constructor, still open for parameters.
     * @param config      the derived attachment's storage and naming configuration.
     */
    public static void appendTo(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructor,
        final FileControllerGeneratorConfig config) {

        AttachmentFields.inject(builder, constructor, SpringFileClassNames.JOB_QUEUE_PORT, JOB_QUEUE_FIELD);
        builder.addMethod(MethodSpec.methodBuilder(METHOD)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringFileClassNames.GET_MAPPING).addMember("value", "$S", PATH).build())
            .returns(SpringFileClassNames.JOB_STATUS)
            .addParameter(ParameterSpec.builder(config.ownerIdType(), ID_PARAM)
                .addAnnotation(SpringFileClassNames.PATH_VARIABLE)
                .build())
            .addStatement(
                "return $N.jobs($T.$N, $N.toString()).stream()\n    .findFirst()\n    .map($T::of)\n"
                    + "    .orElseThrow(() -> new $T($T.NOT_FOUND))",
                JOB_QUEUE_FIELD, handlerOf(config), DerivationJobGenerator.KIND_CONSTANT, ID_PARAM,
                SpringFileClassNames.JOB_STATUS, SpringFileClassNames.RESPONSE_STATUS_EXCEPTION,
                SpringFileClassNames.HTTP_STATUS)
            .build());
    }

    /**
     * The generated job handler deriving the attachment a controller serves.
     *
     * @param  config the derived attachment's storage and naming configuration.
     * @return        the handler's type, publishing the job kind.
     */
    public static ClassName handlerOf(final FileControllerGeneratorConfig config) {

        return DerivationJobGenerator.handlerType(config.packageName(), config.entitySimpleName());
    }
}
