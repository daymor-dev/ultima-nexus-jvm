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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Shared parameter-spec builders for the delegating write-endpoint
 * overrides a generated controller emits.
 *
 * <p>
 * A {@code @PreAuthorize} security override and an {@code @Async}
 * {@code 202 Accepted} override both re-declare a write handler
 * ({@code save} / {@code updateById} / {@code patchById} /
 * {@code deleteById}) so they can intercept it before delegating to the
 * framework's super-interface default. Spring binds a method to a request
 * by its parameter annotations, so each override must reproduce the exact
 * {@code @PathVariable} / {@code @RequestBody} /
 * {@code @RequestHeader(required = false)} binding the default declares.
 * Centralising those parameter specs here keeps the two weaves
 * byte-for-byte consistent and avoids the binding drifting between them.
 * The validated request-body parameter itself comes from
 * {@link RequestBodyValidation}, which also decides its validation groups.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class WriteOverrideParameters {

    /** Path-variable id parameter name. */
    static final String ID_PARAM = "id";

    /** Request-body parameter name reused across save / update / patch overrides. */
    static final String BODY_PARAM = "body";

    /** Request-content-type header parameter name on multi-strategy patch. */
    static final String CONTENT_TYPE_PARAM = "contentType";

    /** Inbound write-side {@code If-Match} parameter name. */
    static final String IF_MATCH_PARAM = "ifMatch";

    /** Inbound write-side {@code If-Unmodified-Since} parameter name. */
    static final String IF_UNMODIFIED_SINCE_PARAM = "ifUnmodifiedSince";

    /** Constant on {@link org.springframework.http.HttpHeaders} for {@code If-Match}. */
    static final String IF_MATCH = "IF_MATCH";

    /** Constant on {@link org.springframework.http.HttpHeaders} for {@code If-Unmodified-Since}. */
    static final String IF_UNMODIFIED_SINCE = "IF_UNMODIFIED_SINCE";

    /** Constant on {@link org.springframework.http.HttpHeaders} for {@code Content-Type}. */
    static final String CONTENT_TYPE = "CONTENT_TYPE";

    /** Spring's {@code org.springframework.web.bind.annotation} package. */
    private static final String SPRING_WEB_BIND = "org.springframework.web.bind.annotation";

    /** Spring's {@code @PathVariable} annotation. */
    private static final ClassName PATH_VARIABLE = ClassName.get(SPRING_WEB_BIND, "PathVariable");

    /** Spring's {@code @RequestBody} annotation. */
    private static final ClassName REQUEST_BODY = ClassName.get(SPRING_WEB_BIND, "RequestBody");

    /** Spring's {@code @RequestHeader} annotation. */
    private static final ClassName REQUEST_HEADER = ClassName.get(SPRING_WEB_BIND, "RequestHeader");

    /** Spring's {@code HttpHeaders} constants holder. */
    private static final ClassName HTTP_HEADERS = ClassName.get("org.springframework.http", "HttpHeaders");

    /** {@code byte[]} type used for the multi-strategy patch-by-id body parameter. */
    private static final ArrayTypeName BYTE_ARRAY = ArrayTypeName.of(TypeName.BYTE);

    /** {@code @RequestHeader} / {@code @PathVariable} value member name. */
    private static final String VALUE = "value";

    /** {@code @RequestHeader} required member name. */
    private static final String REQUIRED_MEMBER = "required";

    private WriteOverrideParameters() {

        // Not instantiable
    }

    /**
     * Returns the {@code @PathVariable("id")} id parameter spec.
     *
     * @param  boxedId the boxed id type.
     * @return         the id path-variable parameter.
     */
    static ParameterSpec idPathVariable(final TypeName boxedId) {

        return ParameterSpec.builder(boxedId, ID_PARAM, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(PATH_VARIABLE).addMember(VALUE, "$S", ID_PARAM).build())
            .build();
    }

    /**
     * Returns the {@code byte[] @RequestBody} parameter spec for the
     * multi-strategy patch handler.
     *
     * @return the raw-body patch parameter.
     */
    static ParameterSpec patchBodyParameter() {

        return ParameterSpec.builder(BYTE_ARRAY, BODY_PARAM, Modifier.FINAL).addAnnotation(REQUEST_BODY).build();
    }

    /**
     * Returns an optional {@code @RequestHeader(required = false) @Nullable
     * String} parameter spec.
     *
     * @param  paramName      the parameter name.
     * @param  headerConstant the {@link org.springframework.http.HttpHeaders}
     *                        constant naming the header.
     * @return                the optional-header parameter.
     */
    static ParameterSpec optionalHeaderParameter(final String paramName, final String headerConstant) {

        return ParameterSpec.builder(String.class, paramName, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(REQUEST_HEADER)
                .addMember(VALUE, "$T.$L", HTTP_HEADERS, headerConstant)
                .addMember(REQUIRED_MEMBER, "$L", false)
                .build())
            .addAnnotation(ProcessorClassNames.NULLABLE)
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
