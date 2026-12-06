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

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;
import com.squareup.javapoet.WildcardTypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Emits the {@code {Entity}OwnershipSpec} bean that hands the generated
 * repository its owner predicate.
 *
 * <p>
 * A generated repository is an interface, so it cannot hold an injected
 * resolver; its {@code customSpec()} is a no-argument default. This follows the
 * same static-holder shape the custom-spec resolver already uses: the component
 * publishes itself on construction and the interface reaches it through a static
 * accessor.
 * </p>
 *
 * <p>
 * The predicate is resolved per call rather than cached, because it depends on
 * the authenticated subject and a cached one would serve the first caller's rows
 * to everybody.
 * </p>
 *
 * {@snippet :
 *
 * JavaFile file = OwnershipSpecResolverGenerator.generate(config);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class OwnershipSpecResolverGenerator {

    /** The generated class-name suffix. */
    static final String SUFFIX = "OwnershipSpec";

    /** The security-contract package holding the runtime types. */
    private static final String SECURITY_CONTRACT_PKG = "dev.daymor.ultimanexus.jvm.application.contract.security";

    /** The typed refusal of a read whose ownership scope is unavailable. */
    private static final ClassName OWNERSHIP_UNAVAILABLE
        = ClassName.get("dev.daymor.ultimanexus.jvm.application.exception", "OwnershipUnavailableException");

    /** The runtime registry of declared policies. */
    private static final ClassName REGISTRY = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipRegistry");

    /** The runtime resolver turning a policy into a scope. */
    private static final ClassName RESOLVER = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipResolver");

    /** The runtime policy record. */
    private static final ClassName POLICY = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipPolicy");

    /** The name of the writable narrowing, of the method and of the transition scope it asks. */
    private static final String WRITABLE = "writable";

    /** The narrowing a running lifecycle transition applies to the scope its load and write use. */
    private static final ClassName TRANSITION_SCOPES = ClassName.get(SECURITY_CONTRACT_PKG, "TransitionScopes");

    /** The resolved scope the write check reads. */
    private static final ClassName SCOPE = ClassName.get(SECURITY_CONTRACT_PKG, "OwnershipScope");

    /** JavaPoet statement looking the entity's policy up in the registry. */
    private static final String LOOKUP_POLICY = "final $T<$T> declared = $N.policyFor($S)";

    /** JavaPoet condition guarding an entity with no declared policy. */
    private static final String IF_UNDECLARED = "if (declared.isEmpty())";

    /** JavaPoet condition guarding a holder no bean has published yet. */
    private static final String IF_NO_HOLDER = "if ($N == null)";

    /** The package of the Spring Data filter runtime. */
    private static final String FILTER_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter";

    /** The specification renderer. */
    private static final ClassName SPECIFICATIONS = ClassName.get(FILTER_PACKAGE, "OwnershipSpecifications");

    /** The parent-row lookup an owned-through entity's predicate is built from. */
    private static final ClassName OWNED_PARENT_ROWS = ClassName.get(FILTER_PACKAGE, "OwnedParentRows");

    /** The row lookup answering whether a referenced row is one the caller may read. */
    private static final ClassName OWNED_TARGET_ROWS = ClassName.get(FILTER_PACKAGE, "OwnedTargetRows");

    /** The {@code java.util.Optional} type the registry lookup returns. */
    private static final ClassName OPTIONAL = ClassName.get("java.util", "Optional");

    /** The entity-manager parameter name of the generated lookups. */
    private static final String ENTITY_MANAGER_PARAM = "entityManager";

    /** The registry field and constructor parameter name. */
    private static final String REGISTRY_FIELD = "registry";

    /** The resolver field and constructor parameter name. */
    private static final String RESOLVER_FIELD = "resolver";

    /** The static holder field name. */
    private static final String HOLDER = "holder";

    /** The annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The emitted field assignment, shared by the two constructor parameters. */
    private static final String ASSIGN_FIELD = "this.$N = $N";

    /** The emitted early return, shared by the two absent-value guards. */
    private static final String RETURN_NULL = "return null";

    /** Reads the declared policy, failing closed when none is registered. */
    private static final String POLICY_LOCAL = "final $T policy = policy()";

    /** Returns the read specification for the resolved policy. */
    private static final String RETURN_SCOPED = "return $T.scoped($T.read($N.resolve(policy)), policy)";

    /** The row lookups' identifier parameter. */
    private static final String ID_PARAM = "id";

    private OwnershipSpecResolverGenerator() {

        // Not instantiable
    }

    /**
     * Appends the ownership-spec bean when the entity's rows belong to a
     * subject; a no-op otherwise.
     *
     * <p>
     * The declaration check lives here rather than at the call site so an
     * un-owned entity emits nothing without every caller having to remember to
     * ask.
     * </p>
     *
     * @param sink          the destination list of Java files.
     * @param metadata      the entity metadata.
     * @param processorName the invoking processor.
     */
    static void appendTo(final List<JavaFile> sink, final EntityMetadata metadata, final String processorName) {

        if (!metadata.owned()) {

            return;
        }
        sink.add(generate(metadata.packageName(), metadata.entitySimpleName(), metadata.entityTypeName(),
            metadata.ownership().derived(), processorName));
    }

    /**
     * Generates the ownership-spec bean for the entity.
     *
     * @param  packageName      the package the bean lives in.
     * @param  entitySimpleName the entity's simple name.
     * @param  entityType       the generated entity type the specification
     *                          narrows.
     * @param  derived          whether the entity inherits its ownership from a parent.
     * @param  processorName    the invoking processor, embedded in
     *                          {@code @Generated}.
     * @return                  the generated Java file.
     */
    static JavaFile generate(
        final String packageName, final String entitySimpleName, final ClassName entityType, final boolean derived,
        final String processorName) {

        final ClassName resolverType = ClassName.get(packageName, entitySimpleName + SUFFIX);
        final ParameterizedTypeName specType = ParameterizedTypeName.get(SpringClassNames.SPECIFICATION, entityType);

        final TypeSpec type = TypeSpec.classBuilder(entitySimpleName + SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(AnnotationSpec.builder(Generated.class).addMember(VALUE, "$S", processorName).build())
            .addField(FieldSpec.builder(resolverType, HOLDER, Modifier.PRIVATE, Modifier.STATIC, Modifier.VOLATILE)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .build())
            .addField(FieldSpec.builder(REGISTRY, REGISTRY_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addField(FieldSpec.builder(RESOLVER, RESOLVER_FIELD, Modifier.PRIVATE, Modifier.FINAL).build())
            .addMethod(constructor(REGISTRY, RESOLVER))
            .addMethod(resolveMethod(specType, entitySimpleName))
            .addMethod(staticResolveMethod(specType))
            .addMethod(requireReadableMethod(specType, resolverType, entitySimpleName))
            .addMethod(scopeMethod(entitySimpleName))
            .addMethod(staticScopeMethod())
            .addMethod(rowMethod("readableRow", specType,
                CodeBlock.of("$T.read($N.resolve(policy))", TRANSITION_SCOPES, RESOLVER_FIELD)))
            .addMethod(rowMethod("writableRow", specType,
                CodeBlock.of("$T.writable($N.resolve(policy))", TRANSITION_SCOPES, RESOLVER_FIELD)))
            .addMethod(MethodSpec.methodBuilder("readable")
                .addModifiers(Modifier.PUBLIC)
                .returns(specType)
                .addStatement(POLICY_LOCAL, POLICY)
                .addStatement(RETURN_SCOPED, SPECIFICATIONS, TRANSITION_SCOPES, RESOLVER_FIELD)
                .build())
            .addMethod(writableMethod(specType))
            .addMethod(writeScopeMethod())
            .addMethod(scopeOfPolicyMethod("readScope", "read"))
            .addMethod(scopeOfPolicyMethod("writableScope", WRITABLE))
            .addMethod(policyMethod(entitySimpleName))
            .addMethod(readableReferenceMethod())
            .addMethods(parentMethods(derived))
            .build();

        return JavaFile.builder(packageName, type).indent("    ").skipJavaLangImports(true).build();
    }

    // An entity owned through a parent has to ask whether the parent it names is writable: the parent is a row
    // of another table, so the answer is the parent's own predicate applied to it, under the scope this entity
    // resolves (which is the parent's).
    private static List<MethodSpec> parentMethods(final boolean derived) {

        if (!derived) {

            return List.of();
        }

        return List
            .of(MethodSpec.methodBuilder("parentPolicy")
                .addModifiers(Modifier.PUBLIC)
                .returns(POLICY)
                .addStatement("return policy().parentView()")
                .build(),
                MethodSpec.methodBuilder("writableParent")
                    .addModifiers(Modifier.PUBLIC)
                    .returns(boolean.class)
                    .addParameter(ParameterSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_PARAM)
                        .addModifiers(Modifier.FINAL)
                        .build())
                    .addParameter(ParameterSpec
                        .builder(ParameterizedTypeName.get(ClassName.get(Class.class),
                            WildcardTypeName.subtypeOf(Object.class)), "parentType")
                        .addModifiers(Modifier.FINAL)
                        .build())
                    .addParameter(ParameterSpec.builder(Object.class, "parentId").addModifiers(Modifier.FINAL).build())
                    .addStatement(POLICY_LOCAL, POLICY)
                    .addStatement("return $T.writable(entityManager, parentType, parentId, $N.resolve(policy), policy)",
                        OWNED_PARENT_ROWS, RESOLVER_FIELD)
                    .build());
    }

    // A write that references a row of this entity names it by identifier alone, so the referencing adapter asks
    // this bean, which owns the predicate, whether the caller reads that row. Fails closed like the by-id lookups.
    private static MethodSpec readableReferenceMethod() {

        return MethodSpec.methodBuilder("readableReference")
            .addModifiers(Modifier.PUBLIC)
            .returns(boolean.class)
            .addParameter(ParameterSpec.builder(SpringClassNames.ENTITY_MANAGER, ENTITY_MANAGER_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(
                ParameterizedTypeName.get(ClassName.get(Class.class), WildcardTypeName.subtypeOf(Object.class)), "type")
                .addModifiers(Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(Object.class, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String.class, "writerType").addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(String.class, "writerKey").addModifiers(Modifier.FINAL).build())
            .beginControlFlow("if ($T.active())", TRANSITION_SCOPES)
            .addStatement("return true")
            .endControlFlow()
            .addStatement(POLICY_LOCAL, POLICY)
            // A row that is itself a grant of this entity names the row it opens: that reference is checked
            // against the owner's writable scope, so a grantee or a reader of a published row cannot hand it on.
            .addStatement("final $T scope = policy.grantedBy(writerType, writerKey) ? $T.writable($N.resolve(policy))"
                + " : $N.resolve(policy)", SCOPE, TRANSITION_SCOPES, RESOLVER_FIELD, RESOLVER_FIELD)
            .addStatement("return $T.readable(entityManager, type, $N, scope, policy)", OWNED_TARGET_ROWS, ID_PARAM)
            .build();
    }

    private static MethodSpec constructor(final ClassName registry, final ClassName resolver) {

        return MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(registry, REGISTRY_FIELD).addModifiers(Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(resolver, RESOLVER_FIELD).addModifiers(Modifier.FINAL).build())
            .addStatement(ASSIGN_FIELD, REGISTRY_FIELD, REGISTRY_FIELD)
            .addStatement(ASSIGN_FIELD, RESOLVER_FIELD, RESOLVER_FIELD)
            .addStatement("$N = this", HOLDER)
            .build();
    }

    private static MethodSpec resolveMethod(final ParameterizedTypeName specType, final String entitySimpleName) {

        return MethodSpec.methodBuilder("resolve")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(specType)
            .addStatement(LOOKUP_POLICY, OPTIONAL, POLICY, REGISTRY_FIELD, entitySimpleName)
            .beginControlFlow(IF_UNDECLARED)
            .addStatement(RETURN_NULL)
            .endControlFlow()
            .addStatement("final $T policy = declared.get()", POLICY)
            .addStatement(RETURN_SCOPED, SPECIFICATIONS, TRANSITION_SCOPES, RESOLVER_FIELD)
            .build();
    }

    // The write side needs the scope itself, not a Specification: a Specification narrows a query and
    // there is no query to narrow when deciding whether a NEW row may carry an owner. Published beside
    // the read spec through the same holder, so one bean answers both halves of the declaration.
    private static MethodSpec scopeMethod(final String entitySimpleName) {

        return MethodSpec.methodBuilder("scope")
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(SCOPE)
            .addStatement(LOOKUP_POLICY, OPTIONAL, POLICY, REGISTRY_FIELD, entitySimpleName)
            .beginControlFlow(IF_UNDECLARED)
            .addStatement(RETURN_NULL)
            .endControlFlow()
            .addStatement("return $N.resolve(declared.get())", RESOLVER_FIELD)
            .build();
    }

    // The by-id lookups the persistence adapter addresses a row through. Unlike the query spec above they
    // fail closed: the adapter is only generated for an owned entity, whose policy is always contributed,
    // so a missing one is a wiring defect -- and answering it with an unrestricted lookup would disclose
    // every row by id.
    private static
        MethodSpec rowMethod(final String name, final ParameterizedTypeName specType, final CodeBlock scope) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(specType)
            .addParameter(ParameterSpec.builder(Object.class, ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(POLICY_LOCAL, POLICY)
            .addStatement("return $T.row($N, $L, policy)", SPECIFICATIONS, ID_PARAM, scope)
            .build();
    }

    // The rows a filtered write may reach. Fails closed like the by-id lookups: the persistence adapter
    // asking for it exists only for an owned entity, and an unrestricted write would reach every row.
    private static MethodSpec writableMethod(final ParameterizedTypeName specType) {

        return MethodSpec.methodBuilder(WRITABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(specType)
            .addStatement(POLICY_LOCAL, POLICY)
            .addStatement("return $T.scoped($T.writable($N.resolve(policy)), policy)", SPECIFICATIONS,
                TRANSITION_SCOPES, RESOLVER_FIELD)
            .build();
    }

    // The scope a filtered write decides each stored row's owner against, failing closed for the same reason.
    private static MethodSpec writeScopeMethod() {

        return MethodSpec.methodBuilder("writeScope")
            .addModifiers(Modifier.PUBLIC)
            .returns(SCOPE)
            .addStatement("return $N.resolve(policy())", RESOLVER_FIELD)
            .build();
    }

    // The scopes a store whose rows are not addressed through a Specification -- the JDBC and jOOQ adapters --
    // narrows its by-id statements and filtered reads with: the rows the caller may read, and the part of them
    // the caller may also change. Fail closed like the lookups above, for the same reason.
    private static MethodSpec scopeOfPolicyMethod(final String name, final String narrowing) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .returns(SCOPE)
            .addStatement("return $T.$L($N.resolve(policy()))", TRANSITION_SCOPES, narrowing, RESOLVER_FIELD)
            .build();
    }

    private static MethodSpec policyMethod(final String entitySimpleName) {

        return MethodSpec.methodBuilder("policy")
            .addModifiers(Modifier.PUBLIC)
            .returns(POLICY)
            .addStatement("return $N.policyFor($S).orElseThrow(() -> new $T($S))", REGISTRY_FIELD, entitySimpleName,
                IllegalStateException.class,
                entitySimpleName + " declares @OwnedBy but no ownership policy is registered for it")
            .build();
    }

    private static MethodSpec staticScopeMethod() {

        return MethodSpec.methodBuilder("resolveOwnershipScope")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(SCOPE)
            .beginControlFlow(IF_NO_HOLDER, HOLDER)
            .addStatement(RETURN_NULL)
            .endControlFlow()
            .addStatement("return $N.scope()", HOLDER)
            .build();
    }

    // For a read that does not pass through the generated repository, which is the only place a missing bean
    // can be told from an unowned entity: here there is no "unowned", so an absent bean refuses the read.
    private static MethodSpec requireReadableMethod(
        final ParameterizedTypeName specType, final ClassName resolverType, final String entitySimpleName) {

        return MethodSpec.methodBuilder("requireReadable")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .returns(specType)
            .addStatement("final $T current = $N", resolverType, HOLDER)
            .beginControlFlow("if (current == null)")
            .addStatement("throw new $T($S)", OWNERSHIP_UNAVAILABLE, entitySimpleName)
            .endControlFlow()
            .addStatement("return current.readable()")
            .build();
    }

    private static MethodSpec staticResolveMethod(final ParameterizedTypeName specType) {

        return MethodSpec.methodBuilder("resolveOwnershipSpec")
            .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .returns(specType)
            .beginControlFlow(IF_NO_HOLDER, HOLDER)
            .addStatement(RETURN_NULL)
            .endControlFlow()
            .addStatement("return $N.resolve()", HOLDER)
            .build();
    }
}
