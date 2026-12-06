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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;

/**
 * Narrows a JPA link port's reads and writes to the rows of an owned target the
 * caller may reach.
 *
 * <p>
 * A link acts on the target's rows from the other side of the association, so where
 * the target declares {@code @OwnedBy} they are narrowed by the target's own ownership
 * bean — the listing to the target rows the caller may read, and a link or unlink to a
 * target they may change, which is otherwise reported as absent. Every method renders
 * the unnarrowed code when the target is not owned, so the emitter can call them
 * unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * JpaLinkTargetOwnership ownership = new JpaLinkTargetOwnership(context);
 *
 * CodeBlock linked = ownership.narrowed(CodeBlock.of("linkedTo($N)", "trackId"));
 * }
 *
 * @author Malcolm Rozé
 * @see    JpaLinkOutputPortEmitter
 * @since  0.9.0
 */
final class JpaLinkTargetOwnership {

    /** The injected target ownership bean's field. */
    private static final String FIELD = "targetOwnership";

    /**
     * The generated ownership bean's suffix, spelled out rather than shared with the
     * stack module that emits the bean, which depends on this one.
     */
    private static final String SPEC_SUFFIX = "OwnershipSpec";

    /** The link whose target is narrowed. */
    private final LinkStackContext context;

    /** What acting on the target's rows takes. */
    private final TargetAccess target;

    /**
     * Creates the narrowing for one link.
     *
     * @param link the link surface.
     */
    JpaLinkTargetOwnership(final LinkStackContext link) {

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
     * Declares the injected target ownership bean when the target is owned.
     *
     * @param port        the port type being built.
     * @param constructor its constructor, which receives the bean.
     * @param assignment  the constructor's field-assignment template.
     */
    void inject(final TypeSpec.Builder port, final MethodSpec.Builder constructor, final String assignment) {

        if (!applies()) {

            return;
        }
        port.addField(FieldSpec.builder(type(), FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor.addParameter(ParameterSpec.builder(type(), FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(assignment, FIELD, FIELD);
    }

    /**
     * Returns the specification selecting linked rows, narrowed to those the caller
     * may read when the target is owned.
     *
     * @param  linked the specification selecting the linked rows.
     * @return        the specification to query with.
     */
    CodeBlock narrowed(final CodeBlock linked) {

        if (!applies()) {

            return linked;
        }
        return CodeBlock.of("$L.and($N.readable())", linked, FIELD);
    }

    /**
     * Refuses a link or unlink whose target the caller may not change, when the
     * target is owned.
     *
     * @param method     the write method being built.
     * @param targetRepo the target repository field.
     * @param targetId   the target id expression.
     * @param key        the link key parameter a refusal names.
     */
    void refuseUnwritableTarget(
        final MethodSpec.Builder method, final String targetRepo, final CodeBlock targetId, final String key) {

        if (!applies()) {

            return;
        }
        method.beginControlFlow("if (!$N.exists($N.writableRow($L)))", targetRepo, FIELD, targetId)
            .addStatement("throw new $T($S, $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, target.entityName(), key)
            .endControlFlow();
    }

    /**
     * Returns whether a link is visible to the caller: its target must be one they
     * may read, when the target is owned.
     *
     * @param  targetRepo the target repository field.
     * @param  targetId   the target id expression.
     * @param  exists     the unnarrowed existence check.
     * @return            the boolean expression.
     */
    CodeBlock visible(final String targetRepo, final CodeBlock targetId, final CodeBlock exists) {

        if (!applies()) {

            return exists;
        }
        return CodeBlock.of("$N.exists($N.readableRow($L)) && $L", targetRepo, FIELD, targetId, exists);
    }

    private ClassName type() {

        return ClassName.get(context.relationship().targetEntityType().packageName(),
            target.entityName() + SPEC_SUFFIX);
    }
}
