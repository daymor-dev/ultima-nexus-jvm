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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;

/**
 * Emits the audit stamping of the generated reactive R2DBC adapter of an auditable entity: the injected
 * {@code ReactiveAuditStamp}, the mark taken on subscription of each write and the entity builder calls that put it on
 * the row.
 *
 * <p>
 * Spring Data R2DBC's auditing callback decides between "created" and "modified" from whether the entity looks new,
 * which an adapter that assigns the identifier itself defeats, and the conditional writer is a statement that runs no
 * entity callback at all. The adapter therefore stamps the entity itself on every write: the creation and
 * last-modification instants and authors are set from one mark. The mark is a {@code Mono} that is part of the write's
 * own chain, so the author is read from the Reactor context of the subscription that carries the request, resolved
 * from the application's {@code ReactiveAuditorAware} bean. The creation columns are insert-only on the entity, so
 * stamping them again on an update changes nothing stored.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcAuditStampEmitter audit = new R2dbcAuditStampEmitter(metadata);
 *
 * CodeBlock write = audit.stamped("withId", CodeBlock.of("template.insert(stamped)"));
 * // audit.mark().flatMap(mark -> { final AccountEntity stamped = withId.toBuilder()...build(); return ...; })
 * }
 *
 * @author Malcolm Rozé
 * @see    AuditStampEmitter
 * @since  0.9.0
 */
final class R2dbcAuditStampEmitter {

    /** The injected audit-stamp field name. */
    static final String FIELD_NAME = "audit";

    /** The local holding the entity a write stores, in the mark's continuation. */
    static final String STAMPED_LOCAL = "stamped";

    /** The mark local of the continuation. */
    private static final String MARK_LOCAL = "mark";

    /** The runtime package of the audit mark and the blocking stamp, shared with the other relational stores. */
    private static final String RELATIONAL_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.relational";

    /** The runtime package of the reactive stamp. */
    private static final String R2DBC_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc";

    /** The runtime class stamping a write reactively. */
    private static final ClassName REACTIVE_AUDIT_STAMP = ClassName.get(R2DBC_PACKAGE, "ReactiveAuditStamp");

    /** The runtime class naming the properties a partial write sets. */
    private static final ClassName AUDIT_STAMP = ClassName.get(RELATIONAL_PACKAGE, "AuditStamp");

    /** The application's reactive auditor, the hook the author of every write is read from. */
    private static final ClassName REACTIVE_AUDITOR_AWARE
        = ClassName.get("org.springframework.data.domain", "ReactiveAuditorAware");

    /** The provider the auditor is resolved through, so an application without one still starts. */
    private static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** The injected provider parameter name. */
    private static final String PROVIDER_PARAM = "auditors";

    /** The builder chain stamping the four audit properties from the mark of the write. */
    private static final String STAMP_CALLS
        = ".createdAt(mark.at()).createdBy(mark.by()).lastModifiedAt(mark.at()).lastModifiedBy(mark.by())";

    /** The mapped entity the writes store. */
    private final ClassName entityType;

    /** Whether the entity is auditable. */
    private final boolean auditable;

    /**
     * Creates the audit emission for one entity.
     *
     * @param metadata the entity metadata.
     */
    R2dbcAuditStampEmitter(final EntityMetadata metadata) {

        this.entityType = metadata.entityTypeName();
        this.auditable = metadata.auditable();
    }

    /**
     * Returns whether the entity is stamped.
     *
     * @return {@code true} when the entity is auditable.
     */
    boolean applies() {

        return auditable;
    }

    /**
     * Adds the audit-stamp field.
     *
     * @param adapter the adapter under construction.
     */
    void addField(final TypeSpec.Builder adapter) {

        if (auditable) {

            adapter.addField(
                FieldSpec.builder(REACTIVE_AUDIT_STAMP, FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL).build());
        }
    }

    /**
     * Injects the application's reactive auditor and builds the audit stamp over it.
     *
     * <p>
     * The auditor is resolved when a write is stamped, not when the adapter is built, so an application that declares
     * none still starts and several candidates fail the first write rather than the start-up.
     * </p>
     *
     * @param constructor the adapter's constructor under construction.
     */
    void inject(final MethodSpec.Builder constructor) {

        if (!auditable) {

            return;
        }
        constructor
            .addParameter(
                ParameterSpec
                    .builder(
                        ParameterizedTypeName.get(OBJECT_PROVIDER,
                            ParameterizedTypeName.get(REACTIVE_AUDITOR_AWARE, ClassName.get(String.class))),
                        PROVIDER_PARAM)
                    .addModifiers(Modifier.FINAL)
                    .build())
            .addStatement("this.$N = new $T($N::getIfAvailable)", FIELD_NAME, REACTIVE_AUDIT_STAMP, PROVIDER_PARAM);
    }

    /**
     * The name of the variable a write stores: the stamped copy of an auditable entity, otherwise the entity itself.
     *
     * @param  unstamped the name of the entity as the write received it.
     * @return           the name the write must use.
     */
    String entity(final String unstamped) {

        if (!auditable) {

            return unstamped;
        }
        return STAMPED_LOCAL;
    }

    /**
     * Wraps a write so the entity it stores carries the mark of the write, taken when the write subscribes.
     *
     * <p>
     * The write is built over {@link #entity(String)}, which the wrapper declares from the given entity.
     * </p>
     *
     * @param  source an expression of the entity as the write received it.
     * @param  write  the publisher expression of the write, over the stamped entity.
     * @return        the write unchanged for an entity that is not auditable, otherwise the write inside the
     *                continuation of the mark.
     */
    CodeBlock stamped(final String source, final CodeBlock write) {

        if (!auditable) {

            return write;
        }
        return CodeBlock.builder()
            .add("$N.mark().flatMap($N -> {\n", FIELD_NAME, MARK_LOCAL)
            .indent()
            .add("final $T $N = $L.toBuilder()$L.build();\n", entityType, STAMPED_LOCAL, source, STAMP_CALLS)
            .add("return $L;\n", write)
            .unindent()
            .add("})")
            .build();
    }

    /**
     * The expression of the property set a partial write names, widened by the last-modification properties of an
     * auditable entity.
     *
     * @param  fields the name of the parameter holding the properties the caller names.
     * @return        the expression.
     */
    CodeBlock touching(final String fields) {

        if (!auditable) {

            return CodeBlock.of("$N", fields);
        }
        return CodeBlock.of("$T.withModified($N)", AUDIT_STAMP, fields);
    }
}
