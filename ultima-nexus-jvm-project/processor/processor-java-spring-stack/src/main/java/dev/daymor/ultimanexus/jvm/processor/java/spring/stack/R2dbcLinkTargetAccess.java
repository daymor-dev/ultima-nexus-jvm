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

import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Narrows an R2DBC link port's reads and writes to the rows of an owned target the
 * caller may reach.
 *
 * <p>
 * A link acts on the target's rows from the other side of the association, so where
 * the target declares {@code @OwnedBy} they are narrowed with the target's own owner
 * column, through the same resolver its own adapter uses. Every method here renders
 * the plain, unscoped code when the target is not owned, so the emitter can call
 * them unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcLinkTargetAccess ownership = new R2dbcLinkTargetAccess(context);
 *
 * CodeBlock linked = ownership.narrowed(CodeBlock.of("$T.where($S).in(ids)", CRITERIA, "id"));
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcLinkOutputPortEmitter
 * @since  0.9.0
 */
final class R2dbcLinkTargetAccess {

    /** The injected ownership resolver's field. */
    private static final String FIELD = "ownership";

    /** The scope parameter every narrowed method takes first. */
    private static final String SCOPE = "scope";

    /** The link key parameter of the in-scope probe. */
    private static final String KEY = "key";

    /** The link whose target is narrowed. */
    private final LinkStackContext context;

    /** The target's ownership. */
    private final TargetAccess target;

    /**
     * Creates the narrowing for one link.
     *
     * @param link the link surface.
     */
    R2dbcLinkTargetAccess(final LinkStackContext link) {

        this.context = link;
        this.target = link.relationship().targetAccess();
    }

    /**
     * Returns whether the target's rows are owned.
     *
     * @return whether they are narrowed.
     */
    boolean applies() {

        return target.owned();
    }

    /**
     * Returns the port interface the link implements.
     *
     * @return the owned-target peer when the target is owned.
     */
    ClassName portInterface() {

        if (applies()) {

            return R2dbcClassNames.REACTIVE_OWNED_LINK_PORT;
        }
        return R2dbcClassNames.REACTIVE_OUTPUT_PORT_LINK;
    }

    /**
     * Declares the injected resolver on the port of an owned target.
     *
     * @param port        the port type being built.
     * @param constructor its constructor, which receives the resolver.
     */
    void inject(final TypeSpec.Builder port, final MethodSpec.Builder constructor) {

        if (!applies()) {

            return;
        }
        port.addField(
            FieldSpec.builder(R2dbcClassNames.R2DBC_OWNERSHIP_RESOLVER, FIELD, Modifier.PRIVATE, Modifier.FINAL)
                .build());
        constructor.addParameter(
            ParameterSpec.builder(R2dbcClassNames.R2DBC_OWNERSHIP_RESOLVER, FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement("this.$N = $N", FIELD, FIELD);
    }

    /**
     * Adds the scope a read of an owned target is narrowed by, as the method's first
     * parameter.
     *
     * @param method the read method being built.
     */
    void addScopeParameter(final MethodSpec.Builder method) {

        if (applies()) {

            method.addParameter(
                ParameterSpec.builder(R2dbcClassNames.OWNERSHIP_SCOPE, SCOPE).addModifiers(Modifier.FINAL).build());
        }
    }

    /**
     * Returns the criteria selecting target rows, narrowed to the scope when the
     * target is owned.
     *
     * @param  criteria the criteria selecting the linked rows.
     * @return          the criteria to query with.
     */
    CodeBlock narrowed(final CodeBlock criteria) {

        if (!applies()) {

            return criteria;
        }
        return CodeBlock.of("$L.and($N.scoped($S, $S, $S, $N))", criteria, FIELD, target.entityName(),
            target.ownerColumn(), target.publishedColumn(), SCOPE);
    }

    /**
     * Returns whether one target row is within the scope.
     *
     * @param  targetId the target's id expression.
     * @return          a {@code Mono<Boolean>} expression.
     */
    CodeBlock targetInScope(final CodeBlock targetId) {

        return CodeBlock.of("$N.exists($T.query($L), $T.class)", R2dbcLinkOutputPortEmitter.TEMPLATE_FIELD,
            R2dbcClassNames.QUERY,
            narrowed(CodeBlock.of("$T.where($S).is($L)", R2dbcClassNames.CRITERIA, "id", targetId)),
            context.relationship().targetEntityType());
    }

    /**
     * Adds the in-scope probe the owned-target port answers, when the target is owned.
     *
     * @param port the port type being built.
     */
    void addTargetInScope(final TypeSpec.Builder port) {

        if (!applies()) {

            return;
        }
        final String targetIdGetter = "get" + context.relationship().targetSourceType().simpleName() + "Id";
        final MethodSpec.Builder method = MethodSpec.methodBuilder("targetInScope")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Boolean.class)));
        addScopeParameter(method);
        port.addMethod(
            method.addParameter(ParameterSpec.builder(context.compositeKey(), KEY).addModifiers(Modifier.FINAL).build())
                .addStatement("return $T.toFlow($L)", ReactorClassNames.REACTOR_FLOW,
                    targetInScope(CodeBlock.of("$N.$N()", KEY, targetIdGetter)))
                .build());
    }

    private static TypeName flowOf(final TypeName element) {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), element);
    }
}
