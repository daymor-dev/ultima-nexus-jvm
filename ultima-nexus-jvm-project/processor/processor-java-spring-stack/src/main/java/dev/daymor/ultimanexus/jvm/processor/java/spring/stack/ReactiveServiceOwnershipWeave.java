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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Weaves the subject binding into a generated reactive service whose entity
 * declares row ownership.
 *
 * <p>
 * The owner predicate is applied in the persistence adapter, which sits behind a
 * vendor-neutral {@code Flow.Publisher} port — and that boundary discards the
 * reactive security context, so the adapter cannot learn who the caller is. The
 * service can: its method bodies run synchronously inside the request's own
 * execution. Each narrowed operation is therefore overridden to resolve the scope
 * <em>here</em> and pass it to the port as an argument.
 * </p>
 *
 * <p>
 * Binding the subject around the call instead — a thread-local set for the
 * duration of assembling the publisher — does not work and is the mistake this
 * class used to make. Assembly and subscription are different moments: the
 * binding is gone by the time the database client subscribes, so the adapter
 * resolved the anonymous scope and emitted {@code owner IS NULL}. Passing the
 * resolved value as data is the only mechanism that survives the boundary.
 * </p>
 *
 * <p>
 * Writes are covered as well as reads. An unscoped update or delete lets a caller
 * holding an identifier change somebody else's row, which is a worse outcome than
 * reading one; a create has no existing row to compare against and is left alone.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveServiceOwnershipWeave weave = new ReactiveServiceOwnershipWeave(metadata);
 *
 * if (weave.applies()) {
 *
 *     builder.addField(weave.field());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveServiceOwnershipWeave {

    /** The injected scope-resolver field and constructor parameter name. */
    static final String FIELD_NAME = "ownershipScopeResolver";

    /** The field holding what this entity declared about its rows. */
    static final String POLICY_FIELD = "ownershipPolicy";

    /** The registry constructor parameter the policy is read from. */
    static final String REGISTRY_PARAM = "ownershipRegistry";

    /** JavaPoet statement returning a field, shared by both mixin accessors. */
    private static final String RETURN_FIELD = "return $N";

    /** Whether the entity's rows belong to a subject. */
    private final boolean owned;

    /** The entity's simple name, under which its policy is registered. */
    private final String entityName;

    /**
     * Creates a weave for the entity's declared ownership.
     *
     * @param entityMetadata the entity metadata.
     */
    ReactiveServiceOwnershipWeave(final EntityMetadata entityMetadata) {

        this(entityMetadata.owned(), entityMetadata.entitySimpleName());
    }

    private ReactiveServiceOwnershipWeave(final boolean ownedRows, final String entitySimpleName) {

        this.owned = ownedRows;
        this.entityName = entitySimpleName;
    }

    /**
     * A weave for an entity known to be owned, by its name alone.
     *
     * @param  entitySimpleName the owned entity's simple name.
     * @return                  the weave.
     */
    static ReactiveServiceOwnershipWeave ofOwned(final String entitySimpleName) {

        return new ReactiveServiceOwnershipWeave(true, entitySimpleName);
    }

    /**
     * Whether the entity's rows belong to a subject at all.
     *
     * @return {@code true} when the weave applies.
     */
    boolean applies() {

        return owned;
    }

    /**
     * The injected accessor field.
     *
     * @return the field specification.
     */
    FieldSpec field() {

        return FieldSpec
            .builder(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE, FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    /**
     * The field holding this entity's declared policy.
     *
     * <p>
     * Read once from the registry in the constructor rather than looked up per
     * call: the declaration cannot change while the application runs, and a
     * per-call lookup by entity name would make every query depend on a string
     * match.
     * </p>
     *
     * @return the field specification.
     */
    FieldSpec policyField() {

        return FieldSpec
            .builder(ReactiveStackClassNames.OWNERSHIP_POLICY, POLICY_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build();
    }

    /**
     * The registry constructor parameter the policy is read from.
     *
     * @return the parameter specification.
     */
    ParameterSpec registryParameter() {

        return ParameterSpec.builder(ReactiveStackClassNames.OWNERSHIP_REGISTRY, REGISTRY_PARAM)
            .addModifiers(Modifier.FINAL)
            .build();
    }

    /**
     * The statement resolving this entity's policy out of the registry.
     *
     * <p>
     * An entity reaching this code declared {@code @OwnedBy}, so the registry holds
     * its policy; an absent entry means the contribution never registered, which is
     * a wiring defect rather than a state to serve unscoped.
     * </p>
     *
     * @return the assignment statement.
     */
    CodeBlock policyAssignment() {

        return CodeBlock.of("this.$N = $N.policyFor($S).orElseThrow()", POLICY_FIELD, REGISTRY_PARAM, entityName);
    }

    /**
     * The injected accessor constructor parameter.
     *
     * @return the parameter specification.
     */
    ParameterSpec parameter() {

        return ParameterSpec.builder(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE, FIELD_NAME)
            .addModifiers(Modifier.FINAL)
            .build();
    }

    /**
     * The accessors the owned-read mixin declares.
     *
     * <p>
     * Both are read from fields the constructor set, so the resolution the mixin's
     * default method performs costs one virtual call and no lookup.
     * </p>
     *
     * @return the resolver and policy accessors.
     */
    List<MethodSpec> mixinAccessors() {

        return List.of(
            MethodSpec.methodBuilder("getOwnershipScopeResolver")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE)
                .addStatement(RETURN_FIELD, FIELD_NAME)
                .build(),
            MethodSpec.methodBuilder("getOwnershipPolicy")
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .returns(ReactiveStackClassNames.OWNERSHIP_POLICY)
                .addStatement(RETURN_FIELD, POLICY_FIELD)
                .build());
    }
}
