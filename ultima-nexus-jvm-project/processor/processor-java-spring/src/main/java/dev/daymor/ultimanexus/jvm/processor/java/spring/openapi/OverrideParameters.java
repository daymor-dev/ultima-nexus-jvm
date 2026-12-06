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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringWebClassNames;

/**
 * Parameter and return-type builders shared by the single-entity method
 * overrides {@link ControllerOpenApiWeave} and {@link WriteMethodOverrides}
 * emit.
 *
 * <p>
 * Each parameter reproduces the binding the framework's controller
 * interface declares ({@code @PathVariable("id")},
 * {@code @RequestHeader(value = ..., required = false)}) and, when
 * {@link ParameterDescriptionRegistry} knows the parameter, adds the
 * Swagger {@code @Parameter} description springdoc renders.
 * </p>
 *
 * {@snippet :
 *
 * method.addParameter(OverrideParameters.idPathVariable(metadata.boxedIdType()))
 *     .addParameter(OverrideParameters.optionalHeaderParameter("ifMatch", "IF_MATCH"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
final class OverrideParameters {

    /** {@code @Parameter.name} attribute name. */
    private static final String NAME = "name";

    /** Spring's {@code @RequestHeader}. */
    private static final ClassName REQUEST_HEADER
        = ClassName.get("org.springframework.web.bind.annotation", "RequestHeader");

    /** Spring's {@code HttpHeaders} constants holder. */
    private static final ClassName HTTP_HEADERS = ClassName.get("org.springframework.http", "HttpHeaders");

    /** {@code @RequestHeader} / {@code @PathVariable} value member name. */
    private static final String VALUE = "value";

    /** {@code @RequestHeader} required member name. */
    private static final String REQUIRED_MEMBER = "required";

    /** {@code @Parameter.description} attribute used when stamping per-parameter Swagger descriptions. */
    private static final String DESCRIPTION_MEMBER = "description";

    /** Path-variable id parameter name. */
    private static final String ID_PARAM = "id";

    private OverrideParameters() {

        // Not instantiable
    }

    /**
     * Returns the described {@code @PathVariable("id")} parameter.
     *
     * @param  boxedId the boxed id type.
     * @return         the id path-variable parameter.
     */
    static ParameterSpec idPathVariable(final TypeName boxedId) {

        final ParameterSpec.Builder builder = ParameterSpec.builder(boxedId, ID_PARAM, Modifier.FINAL)
            .addAnnotation(
                AnnotationSpec.builder(SpringWebClassNames.PATH_VARIABLE).addMember(VALUE, "$S", ID_PARAM).build());
        addParameterDescription(builder, ID_PARAM);
        return builder.build();
    }

    /**
     * Returns a described optional, nullable {@code String} header
     * parameter bound with {@code @RequestHeader(required = false)}.
     *
     * @param  paramName      the parameter name.
     * @param  headerConstant the {@code HttpHeaders} constant naming the
     *                        header.
     * @return                the optional-header parameter.
     */
    static ParameterSpec optionalHeaderParameter(final String paramName, final String headerConstant) {

        final ParameterSpec.Builder builder = ParameterSpec.builder(String.class, paramName, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$T.$L", HTTP_HEADERS, headerConstant)
                .addMember(REQUIRED_MEMBER, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE);
        addParameterDescription(builder, paramName);
        return builder.build();
    }

    private static void addParameterDescription(final ParameterSpec.Builder builder, final String paramName) {

        ParameterDescriptionRegistry.lookup(paramName)
            .ifPresent(description -> builder.addAnnotation(parameterAnnotation(paramName, description)));
    }

    private static AnnotationSpec parameterAnnotation(final String paramName, final String description) {

        return AnnotationSpec.builder(SpringOpenApiClassNames.PARAMETER)
            .addMember(NAME, "$S", paramName)
            .addMember(DESCRIPTION_MEMBER, "$S", description)
            .build();
    }

    /**
     * Returns the {@code ResponseEntity<?>} return type.
     *
     * @return the wildcard response-entity type.
     */
    static ParameterizedTypeName wildcardResponseEntity() {

        return ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, WildcardTypeName.subtypeOf(Object.class));
    }
}
