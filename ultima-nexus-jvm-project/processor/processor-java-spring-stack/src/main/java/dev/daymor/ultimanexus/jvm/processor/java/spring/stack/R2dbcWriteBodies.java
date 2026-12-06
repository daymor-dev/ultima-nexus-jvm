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

import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits the bodies of the generated reactive adapter's create and replace, and the audit stamping both share with the
 * conditional writes.
 *
 * <p>
 * Split from the adapter generator because the two answer one question the rest of the adapter does not: how an
 * entity the caller built is stored. Each applies the same guards in the same order -- the references the row carries
 * must be readable, the write is confined to the rows the caller may change, and an auditable entity carries the mark
 * of the write -- and keeping them side by side is what stops one of them being left without a guard.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcWriteBodies writes = new R2dbcWriteBodies(metadata, ownership, readScope, trash, "template");
 *
 * CodeBlock save = writes.saveBody();
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcOutputAdapterGenerator
 * @since  0.9.0
 */
final class R2dbcWriteBodies {

    /** Returns a publisher as a flow. */
    private static final String RETURN_FLOW = "return $T.$N($L)";

    /** The {@code ReactorFlow} method converting the Reactor publisher at the port boundary. */
    private static final String TO_FLOW = "toFlow";

    /** The model parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The local holding the model with its identifier assigned. */
    private static final String WITH_ID = "withId";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** Emits the row-ownership narrowing a replacement applies. */
    private final R2dbcOwnershipEmitter ownership;

    /** Checks that the references a row carries name rows the caller may read. */
    private final R2dbcReferenceScope readScope;

    /** Emits the soft-delete restriction a replacement is confined by. */
    private final R2dbcSoftDeleteEmitter trash;

    /** Emits the audit stamping of the rows the writes store. */
    private final R2dbcAuditStampEmitter audit;

    /** The adapter's {@code R2dbcEntityTemplate} field name. */
    private final String templateField;

    /** Emits the write of the collections the store does not map. */
    private final R2dbcCollectionLinks links;

    /**
     * Creates the emitter for one entity's adapter.
     *
     * @param entityMetadata   the entity metadata.
     * @param ownershipEmitter the entity's row-ownership emitter.
     * @param referenceScope   the entity's reference read-scope check.
     * @param softDelete       the entity's soft-delete emitter.
     * @param auditStamp       the entity's audit stamping.
     * @param template         the adapter's template field name.
     */
    R2dbcWriteBodies(
        final EntityMetadata entityMetadata, final R2dbcOwnershipEmitter ownershipEmitter,
        final R2dbcReferenceScope referenceScope, final R2dbcSoftDeleteEmitter softDelete,
        final R2dbcAuditStampEmitter auditStamp, final String template) {

        this.links = new R2dbcCollectionLinks(entityMetadata);
        this.metadata = entityMetadata;
        this.ownership = ownershipEmitter;
        this.readScope = referenceScope;
        this.trash = softDelete;
        this.audit = auditStamp;
        this.templateField = template;
    }

    /**
     * The collections the store does not map, which the writes here and the conditional writes store after the row.
     *
     * @return the emitter of the collections' write.
     */
    R2dbcCollectionLinks collections() {

        return links;
    }

    /**
     * The audit stamping the conditional writes share with the bodies here.
     *
     * @return the stamping emitter.
     */
    R2dbcAuditStampEmitter auditStamp() {

        return audit;
    }

    /**
     * Adds the audit-stamp field of an auditable entity.
     *
     * @param adapter the adapter under construction.
     */
    void addAuditField(final TypeSpec.Builder adapter) {

        audit.addField(adapter);
    }

    /**
     * Injects the application's reactive auditor of an auditable entity.
     *
     * @param constructor the adapter's constructor under construction.
     */
    void injectAuditor(final MethodSpec.Builder constructor) {

        audit.inject(constructor);
    }

    CodeBlock saveBody(final ClassName entityType) {

        final CodeBlock.Builder code = CodeBlock.builder();
        code.addStatement("final $T withId = $N.getId() == null ? $N.toBuilder().id($T.randomUUID()).build() : $N",
            entityType, MODEL_PARAM, MODEL_PARAM, ClassName.get(UUID.class), MODEL_PARAM);
        // Insert unconditionally. An exists-then-update shape turns a create into a silent overwrite of
        // whatever row a caller-supplied id happens to name, answering 201 while replacing another
        // record; updating an existing row is what updateById is for, and a duplicate id is a conflict
        // the database is entitled to refuse.
        code.addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
            links
                .after(
                    audit.stamped(WITH_ID,
                        readScope.guarded(WITH_ID,
                            CodeBlock.of("$N.insert($N)", templateField, audit.entity(WITH_ID)))),
                    WITH_ID + ".getId()", WITH_ID));

        return code.build();
    }

    CodeBlock updateBody(final ClassName entityType) {

        final CodeBlock.Builder code = CodeBlock.builder();
        code.addStatement("final $T withId = $N.toBuilder().id($N).build()", entityType, MODEL_PARAM, ID_PARAM);

        final String row = audit.entity(WITH_ID);
        final CodeBlock write;

        if (ownership.applies()) {

            // The scope sits in the UPDATE itself, not in an existence check before it: an update addresses
            // the row by its id, and a check-then-write would let the row change owner in between. A row
            // outside the scope completes empty — the answer an absent id gives, so the response does not
            // reveal that the row is real.
            write = readScope.guarded(WITH_ID, ownership.reach(null, CodeBlock.of("$N.updateWithin($N, $L)",
                R2dbcConditionalWriteEmitter.FIELD_NAME, row, ownership.scopedCriteria()), false));
        } else if (metadata.versioned() || trash.applies() || audit.applies()) {

            // The writer checks the version the entity carries and writes the next one in the one UPDATE; an
            // entity read from a request carries none, and is then written over the version the row holds.
            // A soft-deleting entity goes through it too, whatever its versioning: its standing criteria sits in
            // the same UPDATE, so a row deleted since it was read is not written and completes empty. An auditable
            // entity goes through it as well: the writer leaves the insert-only creation columns alone, which a
            // whole-entity update would overwrite with the nothing a request carries.
            write = readScope.guarded(WITH_ID, CodeBlock.of("$N.updateWithin($N, $T.empty())",
                R2dbcConditionalWriteEmitter.FIELD_NAME, row, R2dbcClassNames.CRITERIA));
        } else {

            write = readScope.guarded(WITH_ID, CodeBlock.of("$N.update($N)", templateField, row));
        }
        code.addStatement(RETURN_FLOW, ReactorClassNames.REACTOR_FLOW, TO_FLOW,
            links.after(audit.stamped(WITH_ID, write), ID_PARAM, WITH_ID));

        return code.build();
    }
}
