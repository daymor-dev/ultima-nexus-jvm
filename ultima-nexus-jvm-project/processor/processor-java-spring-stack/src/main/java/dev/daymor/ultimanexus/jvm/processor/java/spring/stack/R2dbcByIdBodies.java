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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits the bodies of the generated reactive adapter's by-id lookup, existence check and delete.
 *
 * <p>
 * Split from the adapter generator because the three answer one question that the rest of the adapter does not:
 * which row a bare identifier addresses. They are the paths that never consult a caller's filter, so each has to
 * apply the row restriction itself — the owner of an owned entity, the visibility of a soft-deleting one — and
 * keeping them side by side is what stops one of them being left unrestricted.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcByIdBodies bodies = new R2dbcByIdBodies(ownership, softDelete, references, "template");
 *
 * CodeBlock find = bodies.findBody(entityType);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class R2dbcByIdBodies {

    /** Returns a publisher as a flow. */
    private static final String RETURN_FLOW = "return $T.$N($L)";

    /** The {@code ReactorFlow} method converting the Reactor publisher at the port boundary. */
    private static final String TO_FLOW = "toFlow";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** Emits the row-ownership narrowing every by-id path applies. */
    private final R2dbcOwnershipEmitter ownership;

    /** Emits the visibility restriction of a soft-deleting entity. */
    private final R2dbcSoftDeleteEmitter trash;

    /** Emits how the references of the row read are attached. */
    private final R2dbcReferenceLoaders references;

    /** The adapter's {@code R2dbcEntityTemplate} field name. */
    private final String templateField;

    /**
     * Creates the emitter for one entity's adapter.
     *
     * @param ownershipEmitter the entity's row-ownership emitter.
     * @param softDelete       the entity's soft-delete emitter.
     * @param referenceLoaders the entity's reference loaders.
     * @param template         the adapter's template field name.
     */
    R2dbcByIdBodies(
        final R2dbcOwnershipEmitter ownershipEmitter, final R2dbcSoftDeleteEmitter softDelete,
        final R2dbcReferenceLoaders referenceLoaders, final String template) {

        this.ownership = ownershipEmitter;
        this.trash = softDelete;
        this.references = referenceLoaders;
        this.templateField = template;
    }

    // The three by-id paths narrow through the same owner criteria: without it a caller reads,
    // overwrites and deletes another subject's row by guessing an id, which is the predicate defeated
    // through the one path that never consults a filter.
    private CodeBlock plainIdQuery() {

        return CodeBlock.of("$T.query($L)", R2dbcClassNames.QUERY, trash.idCriteria());
    }

    CodeBlock findBody(final ClassName entityType) {

        if (!ownership.applies()) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.selectOne($L, $T.class)$L)", ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                    templateField, plainIdQuery(), entityType, references.ofOne())
                .build();
        }

        final CodeBlock selected = CodeBlock.of("$N.selectOne($T.query($L), $T.class)$L", templateField,
            R2dbcClassNames.QUERY, trash.ownedIdCriteria(), entityType, references.ofOne());

        return CodeBlock.builder()
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW, ownership.reach(null, selected, false))
            .build();
    }

    CodeBlock existsBody(final ClassName entityType) {

        if (!ownership.applies()) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.exists($L, $T.class))", ReactorClassNames.REACTOR_FLOW, TO_FLOW,
                    templateField, plainIdQuery(), entityType)
                .build();
        }

        final CodeBlock exists = CodeBlock.of("$N.exists($T.query($L), $T.class)", templateField, R2dbcClassNames.QUERY,
            trash.ownedIdCriteria(), entityType);

        return CodeBlock.builder()
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW, ownership.reach(null, exists, false))
            .build();
    }

    CodeBlock deleteBody(final ClassName entityType) {

        if (trash.applies()) {

            return trash.deleteBody(entityType);
        }

        if (!ownership.applies()) {

            return CodeBlock.builder()
                .addStatement("return $T.$N($N.delete($T.class).matching($L).all().then())",
                    ReactorClassNames.REACTOR_FLOW, TO_FLOW, templateField, entityType, plainIdQuery())
                .build();
        }

        // The scope sits in the DELETE, and its affected-row count is the answer: a delete matching no row —
        // absent, or out of scope by the time it ran — is reported as not found, never as a success.
        final CodeBlock deleted = CodeBlock.of(
            "$N.delete($T.class).matching($T.query($L)).all().filter(deleted -> deleted > 0)"
                + ".switchIfEmpty($T.error(() -> new $T($T.class, $N))).then()",
            templateField, entityType, R2dbcClassNames.QUERY, ownership.idCriteria(), ReactorClassNames.MONO,
            OwnedRowClassNames.NOT_FOUND_EXCEPTION, entityType, ID_PARAM);

        return CodeBlock.builder()
            .addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW, ownership.reach(null, deleted, false))
            .build();
    }
}
