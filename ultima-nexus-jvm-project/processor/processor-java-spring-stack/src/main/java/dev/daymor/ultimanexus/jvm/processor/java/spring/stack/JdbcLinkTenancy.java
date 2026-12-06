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
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;

/**
 * Emits the tenant confinement of a generated Spring Data JDBC many-to-many link port.
 *
 * <p>
 * The join table holds no tenant of its own: a pair belongs to the tenant of the rows it joins. So when either
 * side is tenant-scoped, the port checks through confined aggregate operations that the side's row is one of the
 * caller's tenant before it writes, deletes, probes or reads a pair; another tenant's row is answered as an absent
 * one, so a pair joining it is neither created, removed, reported nor listed. The related page is read through the
 * same confined operations, so a tenant-scoped target's rows of another tenant never appear in it.
 * </p>
 *
 * {@snippet :
 *
 * JdbcLinkTenancy tenancy = new JdbcLinkTenancy(context);
 *
 * if (tenancy.applies()) {
 *
 *     builder.addMethod(tenancy.heldMethod());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcLinkOutputPortEmitter
 * @since  0.9.0
 */
final class JdbcLinkTenancy {

    /** The confined aggregate-operations field. */
    static final String TEMPLATE_FIELD = "template";

    /** The method answering whether both rows of a pair are the caller's tenant's. */
    static final String HELD_METHOD = "held";

    /** The constructor parameter receiving the request's tenant holder. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The owner-id parameter of the held check. */
    private static final String OWNER_ID = "ownerId";

    /** The target-id parameter of the held check. */
    private static final String TARGET_ID = "targetId";

    /** The statement opening a row check through the confined operations. */
    private static final String EXISTS = "$N.existsById($N, $T.class)";

    /** The owning entity's stored type. */
    private final ClassName ownerEntity;

    /** The related entity's stored type. */
    private final ClassName targetEntity;

    /** Whether the owning side's rows belong to a tenant. */
    private final boolean ownerTenantScoped;

    /** Whether the related side's rows belong to a tenant. */
    private final boolean targetTenantScoped;

    /** Whether the owning side's rows live in a schema of their own tenant. */
    private final boolean ownerSchema;

    /**
     * Creates the confinement of one link surface.
     *
     * @param context the link surface being generated.
     */
    JdbcLinkTenancy(final LinkStackContext context) {

        this.ownerEntity = context.metadata().entityTypeName();
        this.targetEntity = context.relationship().targetEntityType();
        this.ownerTenantScoped = context.metadata().tenantScope().emitsDiscriminatorColumn();
        this.targetTenantScoped = context.relationship().targetAccess().tenantScoped();
        this.ownerSchema = context.metadata().tenantScope().enabled() && !ownerTenantScoped;
    }

    /**
     * Whether the owning side's rows live in a schema of the tenant's own.
     *
     * <p>
     * The port's statements run on the tenant's routed connection and state no tenant predicate, but each is
     * refused when no tenant is bound.
     * </p>
     *
     * @return {@code true} under the schema strategy.
     */
    boolean schema() {

        return ownerSchema;
    }

    /**
     * Whether either side's rows belong to a tenant.
     *
     * @return {@code true} when the port confines its statements.
     */
    boolean applies() {

        return ownerTenantScoped || targetTenantScoped;
    }

    /**
     * Whether the owning side's rows belong to a tenant.
     *
     * @return {@code true} when a read of the owner's pairs must first find the owner in the caller's tenant.
     */
    boolean ownerScoped() {

        return ownerTenantScoped;
    }

    /**
     * Whether the related side's rows belong to a tenant.
     *
     * @return {@code true} when a read of a target's owners must first find the target in the caller's tenant.
     */
    boolean targetScoped() {

        return targetTenantScoped;
    }

    /**
     * Declares the confined operations and assigns them from the injected template and tenant holder.
     *
     * @param port          the port type being built.
     * @param constructor   its constructor.
     * @param templateParam the constructor parameter receiving the injected template, already declared.
     */
    void inject(final TypeSpec.Builder port, final MethodSpec.Builder constructor, final String templateParam) {

        port.addField(FieldSpec
            .builder(JdbcStackClassNames.JDBC_AGGREGATE_OPERATIONS, TEMPLATE_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build());
        constructor
            .addParameter(ParameterSpec.builder(JdbcStackClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $T.of($N).confine($N)", TEMPLATE_FIELD, JdbcStackClassNames.JDBC_TENANCY,
                TENANT_CONTEXT_PARAM, templateParam);
    }

    /**
     * The method answering whether the rows a pair joins are the caller's tenant's.
     *
     * @return the method.
     */
    MethodSpec heldMethod() {

        final CodeBlock.Builder held = CodeBlock.builder();

        if (ownerTenantScoped) {

            held.add(EXISTS, TEMPLATE_FIELD, OWNER_ID, ownerEntity);
        }

        if (ownerTenantScoped && targetTenantScoped) {

            held.add(" && ");
        }

        if (targetTenantScoped) {

            held.add(EXISTS, TEMPLATE_FIELD, TARGET_ID, targetEntity);
        }
        return MethodSpec.methodBuilder(HELD_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(Object.class, OWNER_ID).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, TARGET_ID).addModifiers(Modifier.FINAL).build())
            .addStatement("return $L", held.build())
            .build();
    }

    /**
     * Returns the guard refusing a pair whose rows are not both the caller's tenant's, as a missing row.
     *
     * @param  ownerId   the owner-id expression.
     * @param  targetId  the target-id expression.
     * @param  ownerName the owning entity's name the refusal reports.
     * @param  key       the expression of the pair's key the refusal reports.
     * @return           the guard.
     */
    CodeBlock
        refuseUnheld(final CodeBlock ownerId, final CodeBlock targetId, final String ownerName, final String key) {

        return CodeBlock.builder()
            .beginControlFlow("if (!$N($L, $L))", HELD_METHOD, ownerId, targetId)
            .addStatement("throw new $T($S, $N)", OwnedRowClassNames.NOT_FOUND_EXCEPTION, ownerName, key)
            .endControlFlow()
            .build();
    }

    /**
     * Returns the check that a single row is the caller's tenant's, through the confined operations.
     *
     * @param  id    the row's id expression.
     * @param  owner whether the row is the owner's, rather than the target's.
     * @return       the boolean expression.
     */
    CodeBlock rowHeld(final String id, final boolean owner) {

        if (owner) {

            return CodeBlock.of(EXISTS, TEMPLATE_FIELD, id, ownerEntity);
        }
        return CodeBlock.of(EXISTS, TEMPLATE_FIELD, id, targetEntity);
    }
}
