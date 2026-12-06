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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Narrows an owned entity's predicate-driven writes to the rows the caller may
 * change, and decides the owner of every row they store, in the generated JPA
 * persistence adapter.
 *
 * <p>
 * A filtered update, patch or delete selects its rows by the caller's filter, so
 * without narrowing it reaches every subject's rows; and an update template or a
 * patch document may name the owner itself, so without a decision it could move
 * the caller's rows into another scope or publish them to everybody. Each filtered
 * write of an owned entity therefore passes the ownership bean's writable rows to
 * the repository — which joins them to the whole query as a conjunct — and claims
 * the template, or each patched row, exactly as a single write claims its row. A
 * refused claim throws inside the write's transaction, so nothing is stored. For
 * an unowned entity every method here renders the plain call, so a generator can
 * use it unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * JpaOwnedFilteredWrites owned = new JpaOwnedFilteredWrites(metadata);
 * method.addStatement("return $N.deleteAllFiltered(filter, limits$L)", "noteRepository", owned.writableRowsArgument());
 * }
 *
 * @author Malcolm Rozé
 * @see    JpaOwnedRows
 * @since  0.9.0
 */
final class JpaOwnedFilteredWrites {

    /** The adapter's private claim method. */
    private static final String CLAIM_METHOD = "claimed";

    /** The claim method's model parameter. */
    private static final String MODEL_PARAM = "model";

    /** The entity whose filtered writes are narrowed. */
    private final EntityMetadata metadata;

    /**
     * Creates the owned filtered-write emission for one entity.
     *
     * @param entity the entity metadata.
     */
    JpaOwnedFilteredWrites(final EntityMetadata entity) {

        this.metadata = entity;
    }

    // An entity owned through a parent has no owner to stamp: its parent is checked by the service, before the
    // adapter is reached, and the filtered rows are already the ones whose parent the caller may write.
    private boolean claims() {

        return metadata.owned() && !metadata.ownership().derived();
    }

    /**
     * Makes the adapter of an owned entity able to decide a stored row's owner:
     * it reads and replaces the owner as the entity's service does, and claims a
     * row against the caller's scope.
     *
     * @param adapter the adapter type being built.
     * @param domain  the entity's domain type.
     */
    void addClaim(final TypeSpec.Builder adapter, final ClassName domain) {

        if (!claims()) {

            return;
        }
        adapter.addSuperinterface(ParameterizedTypeName.get(OwnedRowClassNames.OWNER_ACCESSOR, domain));
        ServiceOwnedWritesWeave.addOwnerAccessors(adapter, metadata);
        adapter.addMethod(MethodSpec.methodBuilder(CLAIM_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(domain)
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("return claimFor($N.writeScope(), $N).orElseThrow(() -> new $T($S))", JpaOwnedRows.FIELD,
                MODEL_PARAM, OwnedRowClassNames.OWNERSHIP_VIOLATION, metadata.entitySimpleName())
            .build());
    }

    /**
     * Returns the model as the write may store it.
     *
     * @param  model the model expression.
     * @return       the claimed model for an owned entity, else {@code model}.
     */
    CodeBlock claimed(final CodeBlock model) {

        if (!claims()) {

            return model;
        }
        return CodeBlock.of("$N($L)", CLAIM_METHOD, model);
    }

    /**
     * Returns the trailing argument narrowing a filtered write to the rows the
     * caller may change.
     *
     * @return {@code ", ownership.writable()"} for an owned entity, else nothing.
     */
    CodeBlock writableRowsArgument() {

        if (!metadata.owned()) {

            return CodeBlock.of("");
        }
        return CodeBlock.of(", $N.writable()", JpaOwnedRows.FIELD);
    }

    /**
     * Returns the lambda rebuilding a patched domain row as the stored entity.
     *
     * @param  domain  the entity's domain type.
     * @param  rebuilt the expression rebuilding the entity from {@code merged} and
     *                 {@code row}.
     * @return         the {@code (merged, row) -> ...} lambda, claiming the patched
     *                 row first for an owned entity.
     */
    CodeBlock rebuildLambda(final ClassName domain, final CodeBlock rebuilt) {

        if (!claims()) {

            return CodeBlock.of("(merged, row) -> $L", rebuilt);
        }
        return CodeBlock.of("(patched, row) -> {\n$>final $T merged = $N(patched);\nreturn $L;\n$<}", domain,
            CLAIM_METHOD, rebuilt);
    }
}
