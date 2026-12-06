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

import java.util.List;
import java.util.Optional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * What the endpoints a parent's declaration puts in the child's stack ask of the child's own security rules.
 *
 * <p>
 * The endpoint is served under the parent's path, so the filter chain applies the
 * parent's role matrix to it and never the child's: a caller allowed to write the
 * parent only would otherwise create children. The child's write roles are
 * required on the endpoint as well, so the caller needs both, and a child's own
 * {@code @PreAuth(save = ...)} expression is checked for every child of the
 * request through a method of the use case, since a method annotation cannot see
 * each child of a request.
 * </p>
 *
 * {@snippet :
 *
 * var authorization = new ChildAuthorization(childMeta);
 *
 * Optional<AnnotationSpec> roles = authorization.writeRoles();
 *
 * Optional<String> expression = authorization.saveExpression();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChildAuthorization {

    /** The use case's per-child authorization method. */
    static final String AUTHORIZE_CHILD = "authorizeChild";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The check of a secured child that names no role. */
    private static final String AUTHENTICATED = "isAuthenticated()";

    /** The body parameter's name, which the child's expression reads as {@code #body}. */
    private static final String BODY = "body";

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /**
     * Creates the authorization of one child.
     *
     * @param childMeta the child entity metadata.
     */
    ChildAuthorization(final EntityMetadata childMeta) {

        this.childMeta = childMeta;
    }

    /**
     * Returns the {@code @PreAuthorize} requiring the child's write roles.
     *
     * @return the annotation, or empty when the child is not secured.
     */
    Optional<AnnotationSpec> writeRoles() {

        final SecurityConfig security = childMeta.dtoContext().securityConfig();

        if (!security.enabled()) {

            return Optional.empty();
        }
        final List<String> writeRoles = security.roleMatrix().writeRoles();

        if (writeRoles.isEmpty()) {

            return Optional.of(
                AnnotationSpec.builder(SpringClassNames.PRE_AUTHORIZE).addMember(VALUE, "$S", AUTHENTICATED).build());
        }
        return Optional.of(SecurityControllerSupport.preAuthorizeForRoles(writeRoles));
    }

    /**
     * Returns the expression requiring the child's read roles.
     *
     * @return the expression, or empty when the child is not secured.
     */
    Optional<String> readExpression() {

        return rolesExpression(childMeta.dtoContext().securityConfig().roleMatrix().readRoles());
    }

    /**
     * Returns the expression requiring the child's write roles.
     *
     * @return the expression, or empty when the child is not secured.
     */
    Optional<String> writeExpression() {

        return rolesExpression(childMeta.dtoContext().securityConfig().roleMatrix().writeRoles());
    }

    private Optional<String> rolesExpression(final List<String> roles) {

        if (!childMeta.dtoContext().securityConfig().enabled()) {

            return Optional.empty();
        }

        if (roles.isEmpty()) {

            return Optional.of(AUTHENTICATED);
        }
        return Optional.of(SecurityControllerSupport.rolesExpression(roles));
    }

    /**
     * Returns the child's own save expression.
     *
     * @return the SpEL expression, or empty when the child declares none.
     */
    Optional<String> saveExpression() {

        final SecurityConfig security = childMeta.dtoContext().securityConfig();

        if (!security.enabled() || !security.preAuth().hasSave()) {

            return Optional.empty();
        }
        return Optional.of(security.preAuth().save());
    }

    /**
     * Returns the use case method carrying the expression, called once per child
     * with the child's request as {@code #body}, as on the child's own create.
     *
     * @param  expression the child's save expression.
     * @return            the method.
     */
    MethodSpec authorizeChild(final String expression) {

        return MethodSpec.methodBuilder(AUTHORIZE_CHILD)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringClassNames.PRE_AUTHORIZE).addMember(VALUE, "$S", expression).build())
            .addParameter(ParameterSpec.builder(childMeta.bodyTypes().request(), BODY, Modifier.FINAL).build())
            .addComment("The expression on this method is the whole check.")
            .build();
    }
}
