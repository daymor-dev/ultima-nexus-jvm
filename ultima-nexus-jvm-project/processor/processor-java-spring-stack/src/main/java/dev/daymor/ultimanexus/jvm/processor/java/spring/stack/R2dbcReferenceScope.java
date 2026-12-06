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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.java.r2dbc.R2dbcReferenceKeys;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedReferenceTargets;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * Emits the check a generated reactive R2DBC adapter runs before it stores a
 * to-one reference to an owned entity.
 *
 * <p>
 * The reference is stored by identifier alone, so the row it names is looked up
 * inside the caller's read scope of the referenced entity, resolved inside the
 * request's own Reactor chain; one the caller may not read is refused as a missing
 * row. The check is composed in front of the write, so nothing is stored for a
 * refused request, and it joins the transaction of the subscription.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcReferenceScope references = new R2dbcReferenceScope(metadata);
 *
 * CodeBlock write = references.guarded("withId", CodeBlock.of("template.insert(withId)"));
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedReferenceTargets
 * @since  0.9.0
 */
final class R2dbcReferenceScope {

    /** The generated method checking every reference of a row. */
    private static final String CHECK_METHOD = "requireReadableReferences";

    /** The field holding the resolver of the caller's scope. */
    private static final String SCOPES_FIELD = "referenceScopes";

    /** The constructor parameter holding the policy registry. */
    private static final String REGISTRY_PARAM = "ownershipRegistry";

    /** The row the check reads the references from. */
    private static final String ROW_PARAM = "row";

    /** The generated method checking that every reference of a row names a row of the caller's tenant. */
    private static final String TENANT_CHECK_METHOD = "requireTenantReferences";

    /** Returns once every check has completed. */
    private static final String RETURN_WHEN = "return $T.when($L)";

    /** Runs a write after a check. */
    private static final String THEN_AFTER = "$N($N).then($L)";

    /** The adapter's template field, through which the tenant-confined lookups run. */
    private static final String TEMPLATE = "template";

    /** The references to owned entities. */
    private final OwnedReferenceTargets targets;

    /** The references to tenant-scoped entities. */
    private final List<PropertyDescriptor> tenantReferences;

    R2dbcReferenceScope(final EntityMetadata metadata) {

        this.targets = OwnedReferenceTargets.of(metadata);
        this.tenantReferences = metadata.tenantScopedTargetReferences();
    }

    /**
     * Whether the entity stores a reference to a tenant-scoped entity, whose row must be the caller's tenant's.
     *
     * @return {@code true} when a write checks its references against the tenant.
     */
    boolean tenantApplies() {

        return !tenantReferences.isEmpty();
    }

    boolean applies() {

        return targets.applies();
    }

    void addFields(final TypeSpec.Builder adapter) {

        if (!applies()) {

            return;
        }
        adapter.addField(FieldSpec
            .builder(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE, SCOPES_FIELD, Modifier.PRIVATE, Modifier.FINAL)
            .build());

        for (final PropertyDescriptor reference: targets.references()) {

            adapter
                .addField(
                    FieldSpec
                        .builder(R2dbcClassNames.R2DBC_OWNED_REFERENCE, referenceField(reference), Modifier.PRIVATE,
                            Modifier.FINAL)
                        .build())
                .addField(
                    FieldSpec
                        .builder(ReactiveStackClassNames.OWNERSHIP_POLICY, policyField(reference), Modifier.PRIVATE,
                            Modifier.FINAL)
                        .build());
        }
    }

    void addConstructorParameters(final MethodSpec.Builder constructor, final String templateField) {

        if (!applies()) {

            return;
        }
        constructor
            .addParameter(ParameterSpec.builder(ReactiveStackClassNames.OWNERSHIP_SCOPE_SOURCE, SCOPES_FIELD)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(ReactiveStackClassNames.OWNERSHIP_REGISTRY, REGISTRY_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement("this.$N = $N", SCOPES_FIELD, SCOPES_FIELD);

        for (final PropertyDescriptor reference: targets.references()) {

            final TargetAccess target = reference.relationship().targetAccess();

            constructor
                .addStatement("this.$N = $N.policyFor($S).orElseThrow()", policyField(reference), REGISTRY_PARAM,
                    target.entityName())
                .addStatement("this.$N = new $T($N, $N, $S, $T.class, $S, $S)", referenceField(reference),
                    R2dbcClassNames.R2DBC_OWNED_REFERENCE, templateField, R2dbcOwnershipEmitter.FIELD_NAME,
                    target.entityName(), reference.relationship().targetEntityType(), target.ownerColumn(),
                    target.publishedColumn());
        }
    }

    MethodSpec checkMethod(final ClassName entityType) {

        final List<PropertyDescriptor> references = targets.references();
        final CodeBlock.Builder checks = CodeBlock.builder();

        for (int index = 0; index < references.size(); index++) {

            final PropertyDescriptor reference = references.get(index);

            if (index > 0) {

                checks.add(",\n");
            }
            checks.add(
                "$N.grantedBy($S, $S) ? $N.requireOwned($N.scopeFor($N), $N.$N())"
                    + " : $N.require($N.scopeFor($N), $N.$N())",
                policyField(reference), entityType.canonicalName(), R2dbcReferenceKeys.keyName(reference),
                referenceField(reference), SCOPES_FIELD, policyField(reference), ROW_PARAM,
                R2dbcReferenceKeys.keyName(reference), referenceField(reference), SCOPES_FIELD, policyField(reference),
                ROW_PARAM, R2dbcReferenceKeys.keyName(reference));
        }
        return MethodSpec.methodBuilder(CHECK_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(entityType, ROW_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_WHEN, ReactorClassNames.MONO, checks.build())
            .build();
    }

    void addTo(final TypeSpec.Builder adapter, final ClassName entityType) {

        if (applies()) {

            adapter.addMethod(checkMethod(entityType));
        }

        if (tenantApplies()) {

            adapter.addMethod(tenantCheckMethod(entityType));
        }
    }

    // A reference is stored by its key alone, so the row it names is looked up through the tenant-confined template:
    // another tenant's row reads as a missing one, and nothing is stored for a request naming it.
    private MethodSpec tenantCheckMethod(final ClassName entityType) {

        final CodeBlock.Builder checks = CodeBlock.builder();

        for (int index = 0; index < tenantReferences.size(); index++) {

            final PropertyDescriptor reference = tenantReferences.get(index);
            final String key = R2dbcReferenceKeys.keyName(reference);

            if (index > 0) {

                checks.add(",\n");
            }
            checks.add(
                "$N.$N() == null ? $T.<$T>empty() : $N.exists($T.query($T.where($S).is($N.$N())), $T.class)"
                    + ".filter($T::booleanValue)"
                    + ".switchIfEmpty($T.error(() -> new $T($S, $N.$N()))).then()",
                ROW_PARAM, key, ReactorClassNames.MONO, Void.class, TEMPLATE, R2dbcClassNames.QUERY,
                R2dbcClassNames.CRITERIA, "id", ROW_PARAM, key, reference.relationship().targetEntityType(),
                Boolean.class, ReactorClassNames.MONO, OwnedRowClassNames.NOT_FOUND_EXCEPTION,
                OwnedReferenceTargets.sourceNameOf(reference), ROW_PARAM, key);
        }
        return MethodSpec.methodBuilder(TENANT_CHECK_METHOD)
            .addModifiers(Modifier.PRIVATE)
            .returns(ParameterizedTypeName.get(ReactorClassNames.MONO, ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(entityType, ROW_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(RETURN_WHEN, ReactorClassNames.MONO, checks.build())
            .build();
    }

    CodeBlock guarded(final String row, final CodeBlock write) {

        return tenantGuarded(row, ownedGuarded(row, write));
    }

    /**
     * The write of a conditional update, with the reference check skipped for a second subject.
     *
     * <p>
     * A transition driven by the second subject of a two-party entity writes the row it loaded with its state
     * changed and every reference untouched, and that subject cannot read the referenced row before the move
     * (an invitee reads the shared entity only once they accepted). Checking the unchanged references against
     * their read scope would refuse the very move the declaration admits, so the check is left to the writes that
     * can change a reference: the ones made with the owner's writable scope.
     * </p>
     *
     * @param  row       the name of the row parameter.
     * @param  scopeName the name of the scope parameter.
     * @param  write     the write to run.
     * @return           the guarded write.
     */
    CodeBlock guardedUnlessParty(final String row, final String scopeName, final CodeBlock write) {

        // The tenant is not a party's privilege: a trusted party skips the owner checks, never the tenant's.
        if (!applies()) {

            return tenantGuarded(row, write);
        }
        return CodeBlock.of("$N.includesParty() ? $L : $L", scopeName, tenantGuarded(row, write),
            tenantGuarded(row, ownedGuarded(row, write)));
    }

    private CodeBlock ownedGuarded(final String row, final CodeBlock write) {

        if (!applies()) {

            return write;
        }
        return CodeBlock.of(THEN_AFTER, CHECK_METHOD, row, write);
    }

    private CodeBlock tenantGuarded(final String row, final CodeBlock write) {

        if (!tenantApplies()) {

            return write;
        }
        return CodeBlock.of(THEN_AFTER, TENANT_CHECK_METHOD, row, write);
    }

    private static String referenceField(final PropertyDescriptor reference) {

        return reference.fieldName() + "Reference";
    }

    private static String policyField(final PropertyDescriptor reference) {

        return reference.fieldName() + "Policy";
    }
}
