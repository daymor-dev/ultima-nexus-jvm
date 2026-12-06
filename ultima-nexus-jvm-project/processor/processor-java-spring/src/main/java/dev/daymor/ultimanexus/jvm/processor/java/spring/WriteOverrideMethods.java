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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Builds the plain delegating {@code save} / {@code updateById} overrides a
 * generated servlet controller emits when it must re-declare a write handler
 * without changing what it does.
 *
 * <p>
 * The override binds the request exactly as the framework's super-interface
 * default does — the parameters come from {@link WriteOverrideParameters} and
 * the body's validation annotation from {@link RequestBodyValidation} — and
 * delegates straight to that default. Weaves that need a hook on the handler
 * (a {@code @PreAuthorize}, the entity's validation groups on the body) share
 * these builders so the re-declared signature stays identical between them.
 * </p>
 *
 * {@snippet :
 *
 * builder.addMethod(WriteOverrideMethods.save(metadata));
 * // @Override
 * // public ResponseEntity<?> save(@Validated(OnCreate.class) @RequestBody final CompanyRequest body) {
 * //     return MvcControllerSave.super.save(body);
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    WriteOverrideParameters
 * @see    RequestBodyValidation
 * @since  0.9.0
 */
final class WriteOverrideMethods {

    /** Method name of the save handler. */
    static final String SAVE_METHOD = "save";

    /** Method name of the update-by-id handler. */
    static final String UPDATE_BY_ID_METHOD = "updateById";

    /** Delegation statement template. */
    private static final String DELEGATE_TEMPLATE = "return $T.super.$N($L)";

    private WriteOverrideMethods() {

        // Not instantiable
    }

    /**
     * Returns the {@code save} override delegating to
     * {@code MvcControllerSave.super.save(body)}.
     *
     * @param  metadata the entity metadata.
     * @return          the delegating save override.
     */
    static MethodSpec save(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(SAVE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteOverrideParameters.wildcardResponseEntity())
            .addParameter(RequestBodyValidation.createRequestBodyParameter(metadata, DomainTypes.requestOf(metadata),
                WriteOverrideParameters.BODY_PARAM))
            .addStatement(DELEGATE_TEMPLATE, SpringClassNames.MVC_CONTROLLER_SAVE, SAVE_METHOD,
                WriteOverrideParameters.BODY_PARAM)
            .build();
    }

    /**
     * Returns the {@code updateById} override delegating to
     * {@code MvcControllerUpdateById.super.updateById(id, body, ifMatch,
     * ifUnmodifiedSince)}.
     *
     * @param  metadata the entity metadata.
     * @return          the delegating update-by-id override.
     */
    static MethodSpec updateById(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(UPDATE_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(WriteOverrideParameters.wildcardResponseEntity())
            .addParameter(WriteOverrideParameters.idPathVariable(metadata.boxedIdType()))
            .addParameter(RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata),
                WriteOverrideParameters.BODY_PARAM))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(WriteOverrideParameters.IF_MATCH_PARAM,
                WriteOverrideParameters.IF_MATCH))
            .addParameter(WriteOverrideParameters.optionalHeaderParameter(
                WriteOverrideParameters.IF_UNMODIFIED_SINCE_PARAM, WriteOverrideParameters.IF_UNMODIFIED_SINCE))
            .addStatement(DELEGATE_TEMPLATE, SpringClassNames.MVC_CONTROLLER_UPDATE_BY_ID, UPDATE_BY_ID_METHOD,
                "id, body, ifMatch, ifUnmodifiedSince")
            .build();
    }
}
