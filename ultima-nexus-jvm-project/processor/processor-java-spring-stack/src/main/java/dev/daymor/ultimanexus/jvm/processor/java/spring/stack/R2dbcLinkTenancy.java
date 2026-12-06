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
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits the tenant confinement of a generated R2DBC many-to-many link port.
 *
 * <p>
 * A link is a row of a join table that holds the two identifiers and nothing else, so the join table itself carries
 * no tenant. The port therefore asks the tenant-confined template, through the entities' own by-identifier reads,
 * whether the rows it is asked about belong to the request's tenant before it reads, creates or removes a pair, and
 * answers another tenant's row exactly as a missing one. The rows the pairs name are read through the same confined
 * template, so the page a link read returns holds only the tenant's rows too.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcLinkTenancy tenancy = new R2dbcLinkTenancy(context);
 *
 * CodeBlock guarded = tenancy.guardedMono(publisher, "ownerId", "targetId");
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcLinkOutputPortEmitter
 * @since  0.9.0
 */
final class R2dbcLinkTenancy {

    /** The method failing with a not-found when the pair is not the tenant's. */
    private static final String REQUIRE_METHOD = "requireHeld";

    /** The constructor parameter receiving the request's tenant holder. */
    private static final String TENANT_CONTEXT_PARAM = "tenantContext";

    /** The constructor parameter receiving the injected template. */
    private static final String INJECTED_TEMPLATE_PARAM = "entityTemplate";

    /** The owner identifier parameter of the require method. */
    private static final String OWNER_ID = "ownerId";

    /** The target identifier parameter of the require method. */
    private static final String TARGET_ID = "targetId";

    /** The lookup of one row by its identifier through the confined template. */
    private static final String EXISTS = "$N.exists($T.query($T.where($S).is($N)), $T.class)";

    /** The entity owning the links. */
    private final ClassName ownerEntity;

    /** The entity the links point at. */
    private final ClassName targetEntity;

    /** The source name of the owner, for the not-found answer. */
    private final String ownerName;

    /** The source name of the target, for the not-found answer. */
    private final String targetName;

    /** Whether the owner's rows belong to a tenant. */
    private final boolean ownerTenantScoped;

    /** Whether the target's rows belong to a tenant. */
    private final boolean targetScoped;

    /** Whether the owner's rows live in the tenant's own schema. */
    private final boolean schema;

    /**
     * Creates the tenant confinement of one link port.
     *
     * @param context the link surface being generated.
     */
    R2dbcLinkTenancy(final LinkStackContext context) {

        this.ownerEntity = context.metadata().entityTypeName();
        this.targetEntity = context.relationship().targetEntityType();
        this.ownerName = context.metadata().entitySimpleName();
        this.targetName = context.relationship().targetSourceType().simpleName();
        this.ownerTenantScoped = context.metadata().tenantScope().enabled();
        this.targetScoped = context.relationship().targetAccess().tenantScoped();
        this.schema = ownerTenantScoped && !context.metadata().tenantScope().emitsDiscriminatorColumn();
    }

    /**
     * Whether the port reaches any tenant-scoped row.
     *
     * @return {@code true} when the port confines its statements.
     */
    boolean applies() {

        return ownerTenantScoped || targetScoped;
    }

    /**
     * Whether the owner's rows are tenant-scoped.
     *
     * @return {@code true} when the owner is checked against the tenant.
     */
    boolean ownerScoped() {

        return ownerTenantScoped;
    }

    /**
     * The name of the constructor parameter receiving the injected template.
     *
     * @param  templateField the port's template field.
     * @return               the parameter name: the field's own when nothing is confined.
     */
    String templateParameter(final String templateField) {

        if (applies()) {

            return INJECTED_TEMPLATE_PARAM;
        }
        return templateField;
    }

    /**
     * Assigns the template field, confined when the port reaches tenant-scoped rows.
     *
     * @param constructor   the port's constructor.
     * @param templateField the port's template field.
     */
    void assignTemplate(final MethodSpec.Builder constructor, final String templateField) {

        if (!applies()) {

            constructor.addStatement("this.$N = $N", templateField, templateField);
            return;
        }
        final CodeBlock tenancy;

        if (schema) {

            tenancy = CodeBlock.of("$T.schema($N, $T.class, $T.class)", R2dbcClassNames.R2DBC_TENANCY,
                TENANT_CONTEXT_PARAM, ownerEntity, targetEntity);
        } else {

            tenancy = CodeBlock.of("$T.rowLevel($N)", R2dbcClassNames.R2DBC_TENANCY, TENANT_CONTEXT_PARAM);
        }
        constructor.addParameter(ParameterSpec.builder(R2dbcClassNames.TENANT_CONTEXT, TENANT_CONTEXT_PARAM)
            .addModifiers(Modifier.FINAL)
            .build()).addStatement("this.$N = $L.confine($N)", templateField, tenancy, INJECTED_TEMPLATE_PARAM);
    }

    /**
     * Adds the method refusing a pair that is not the tenant's.
     *
     * @param port          the port under construction.
     * @param templateField the port's template field.
     */
    void addRequireMethod(final TypeSpec.Builder port, final String templateField) {

        if (!applies()) {

            return;
        }
        final CodeBlock.Builder checks = CodeBlock.builder();

        if (ownerTenantScoped) {

            checks.add(held(templateField, OWNER_ID, ownerEntity, ownerName));
        }

        if (ownerTenantScoped && targetScoped) {

            checks.add(", ");
        }

        if (targetScoped) {

            checks.add(held(templateField, TARGET_ID, targetEntity, targetName));
        }
        port.addMethod(MethodSpec.methodBuilder(REQUIRE_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(Object.class, OWNER_ID).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(Object.class, TARGET_ID).addModifiers(Modifier.FINAL).build())
            .addStatement("return $T.when($L)", ReactorClassNames.MONO, checks.build())
            .build());
    }

    // A row of another tenant answers as a missing one, so a probe learns nothing about it; a side that is not
    // tenant-scoped is not asked.
    private static
        CodeBlock held(final String templateField, final String id, final ClassName entity, final String name) {

        return CodeBlock.of(
            "$N == null ? $T.<$T>empty() : "
                + EXISTS
                + ".filter($T::booleanValue).switchIfEmpty($T.error(() -> new $T($S, $N))).then()",
            id, ReactorClassNames.MONO, Void.class, templateField, R2dbcClassNames.QUERY, R2dbcClassNames.CRITERIA,
            "id", id, entity, Boolean.class, ReactorClassNames.MONO, OwnedRowClassNames.NOT_FOUND_EXCEPTION, name, id);
    }

    /**
     * Wraps a publisher of at most one element so it runs only for a pair the tenant holds.
     *
     * @param  publisher the unconfined publisher.
     * @param  ownerId   the expression naming the owner's identifier.
     * @param  targetId  the expression naming the target's identifier, {@code null} when the call names none.
     * @return           the confined publisher expression, the publisher itself when nothing is confined.
     */
    CodeBlock guardedMono(final CodeBlock publisher, final @Nullable String ownerId, final @Nullable String targetId) {

        if (!applies()) {

            return publisher;
        }
        return CodeBlock.of("$N($L, $L).then($T.defer(() -> $L))", REQUIRE_METHOD, nullable(ownerId),
            nullable(targetId), ReactorClassNames.MONO, publisher);
    }

    /**
     * Wraps a publisher of many elements so it runs only for a pair the tenant holds.
     *
     * @param  publisher the unconfined publisher.
     * @param  ownerId   the expression naming the owner's identifier.
     * @param  targetId  the expression naming the target's identifier, {@code null} when the call names none.
     * @return           the confined publisher expression, the publisher itself when nothing is confined.
     */
    CodeBlock guardedFlux(final CodeBlock publisher, final @Nullable String ownerId, final @Nullable String targetId) {

        if (!applies()) {

            return publisher;
        }
        return CodeBlock.of("$N($L, $L).thenMany($T.defer(() -> $L))", REQUIRE_METHOD, nullable(ownerId),
            nullable(targetId), ReactorClassNames.FLUX, publisher);
    }

    private static String nullable(final @Nullable String id) {

        if (id == null) {

            return "null";
        }
        return id;
    }
}
