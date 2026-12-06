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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedReferenceTargets;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the check a generated Spring Data JDBC adapter runs before it stores a
 * to-one reference to an owned or a tenant-scoped entity.
 *
 * <p>
 * The reference is stored by identifier alone, so the row it names is looked up
 * inside the caller's read scope of the referenced entity; one the caller may not
 * read is refused as a missing row, and so is a row of another tenant. The check runs before the write, so nothing is
 * stored for a refused request. Every method renders nothing for an entity with no
 * such reference, so an emitter can call them unconditionally.
 * </p>
 *
 * {@snippet :
 *
 * JdbcReferenceScope references = new JdbcReferenceScope(metadata, "template", new JdbcTenantScope(metadata));
 *
 * code.add(references.checks("entity"));
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedReferenceTargets
 * @since  0.9.0
 */
final class JdbcReferenceScope {

    /** The thread-bound transition mode, during which references are not re-checked. */
    private static final ClassName TRANSITION_SCOPES
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.contract.security", "TransitionScopes");

    /** The bean accessor reading a reference off the stored entity. */
    private static final String GETTER_PREFIX = "get";

    /** The references to owned entities. */
    private final OwnedReferenceTargets targets;

    /** The adapter's template field. */
    private final String templateField;

    /** The persistence type of the entity being written, which the target's grants are matched against. */
    private final String entityType;

    /** The confinement of references to tenant-scoped entities. */
    private final JdbcTenantScope tenancy;

    JdbcReferenceScope(final EntityMetadata metadata, final String template, final JdbcTenantScope tenantScope) {

        this.entityType = metadata.entityTypeName().canonicalName();
        this.targets = OwnedReferenceTargets.of(metadata);
        this.templateField = template;
        this.tenancy = tenantScope;
    }

    void inject(final TypeSpec.Builder adapter, final MethodSpec.Builder constructor) {

        targets.inject(adapter, constructor, "this.$N = $N");
    }

    CodeBlock checks(final String entityLocal) {

        final CodeBlock.Builder code = CodeBlock.builder();

        for (final PropertyDescriptor reference: targets.references()) {

            final String accessor = GETTER_PREFIX
                + Character.toUpperCase(reference.fieldName().charAt(0))
                + reference.fieldName().substring(1);
            final String ownership = OwnedReferenceTargets.fieldOf(reference);

            code.beginControlFlow(
                "if (!$T.active() && $N.$N() != null && !$T.readable($N, $T.class, $N.$N().getId(), "
                    + "($N.policy().grantedBy($S, $S) ? $N.writableScope() : $N.readScope()), $N.policy()))",
                TRANSITION_SCOPES, entityLocal, accessor, JdbcStackClassNames.JDBC_OWNED_ROWS, templateField,
                reference.relationship().targetEntityType(), entityLocal, accessor, ownership, entityType,
                reference.fieldName(), ownership, ownership, ownership)
                .addStatement("throw new $T($S, $N.$N().getId())", OwnedRowClassNames.NOT_FOUND_EXCEPTION,
                    OwnedReferenceTargets.entityNameOf(reference), entityLocal, accessor)
                .endControlFlow();
        }
        return code.add(tenancy.referenceChecks(templateField, entityLocal)).build();
    }
}
