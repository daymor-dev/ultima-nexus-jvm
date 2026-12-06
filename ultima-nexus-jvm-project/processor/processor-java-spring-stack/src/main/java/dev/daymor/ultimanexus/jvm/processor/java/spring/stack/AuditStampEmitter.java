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
 * Emits the audit stamping of the generated adapter of an auditable entity that no ORM stamps: the injected
 * {@code AuditStamp}, the mark taken for each write and the entity builder calls that put it on the row.
 *
 * <p>
 * Spring Data JDBC and jOOQ run no auditing listener the generated adapter can rely on, so the adapter stamps the
 * entity itself on every write: the creation and last-modification instants and authors are set from one mark, the
 * author resolved from the application's {@code AuditorAware} bean exactly as the JPA stack resolves it. The creation
 * columns are insert-only on the entity, so stamping them again on an update changes nothing stored.
 * </p>
 *
 * {@snippet :
 *
 * AuditStampEmitter audit = new AuditStampEmitter(metadata);
 *
 * String chain = audit.stamp(); // .createdAt(mark.at()).createdBy(mark.by()).lastModifiedAt(...)...
 * }
 *
 * @author Malcolm Rozé
 * @see    EntitySnapshot
 * @since  0.9.0
 */
final class AuditStampEmitter {

    /** The injected audit-stamp field name. */
    static final String FIELD_NAME = "audit";

    /** The local holding the mark of one write. */
    static final String MARK_LOCAL = "mark";

    /** The runtime package of the audit stamp. */
    private static final String RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.relational";

    /** The runtime class stamping a write. */
    private static final ClassName AUDIT_STAMP = ClassName.get(RUNTIME_PACKAGE, "AuditStamp");

    /** The mark one write is stamped with. */
    private static final ClassName AUDIT_MARK = ClassName.get(RUNTIME_PACKAGE, "AuditMark");

    /** The application's auditor, the same bean the JPA stack resolves its author from. */
    private static final ClassName AUDITOR_AWARE = ClassName.get("org.springframework.data.domain", "AuditorAware");

    /** The provider the auditor is resolved through, so an application without one still starts. */
    private static final ClassName OBJECT_PROVIDER
        = ClassName.get("org.springframework.beans.factory", "ObjectProvider");

    /** The injected provider parameter name. */
    private static final String PROVIDER_PARAM = "auditors";

    /** The builder chain stamping the four audit properties from the mark of the write. */
    private static final String STAMP_CALLS
        = ".createdAt(mark.at()).createdBy(mark.by())" + ".lastModifiedAt(mark.at()).lastModifiedBy(mark.by())";

    /** Whether the entity is auditable. */
    private final boolean auditable;

    /**
     * Creates the audit emission for one entity.
     *
     * @param metadata the entity metadata.
     */
    AuditStampEmitter(final EntityMetadata metadata) {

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

            adapter.addField(FieldSpec.builder(AUDIT_STAMP, FIELD_NAME, Modifier.PRIVATE, Modifier.FINAL).build());
        }
    }

    /**
     * Injects the application's auditor and builds the audit stamp over it.
     *
     * @param constructor the adapter's constructor under construction.
     */
    void inject(final MethodSpec.Builder constructor) {

        if (!auditable) {

            return;
        }
        constructor.addParameter(ParameterSpec
            .builder(ParameterizedTypeName.get(OBJECT_PROVIDER,
                ParameterizedTypeName.get(AUDITOR_AWARE, ClassName.get(String.class))), PROVIDER_PARAM)
            .addModifiers(Modifier.FINAL)
            .build()).addStatement("this.$N = new $T($N::getIfAvailable)", FIELD_NAME, AUDIT_STAMP, PROVIDER_PARAM);
    }

    /**
     * The statement taking the mark of one write, empty for an entity that is not auditable.
     *
     * @return the statement.
     */
    CodeBlock mark() {

        if (!auditable) {

            return CodeBlock.of("");
        }
        return CodeBlock.builder().addStatement("final $T $N = $N.mark()", AUDIT_MARK, MARK_LOCAL, FIELD_NAME).build();
    }

    /**
     * The entity builder calls that put the mark on the row, empty for an entity that is not auditable.
     *
     * @return the builder chain, to be placed before {@code build()}.
     */
    String stamp() {

        if (!auditable) {

            return "";
        }
        return STAMP_CALLS;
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
