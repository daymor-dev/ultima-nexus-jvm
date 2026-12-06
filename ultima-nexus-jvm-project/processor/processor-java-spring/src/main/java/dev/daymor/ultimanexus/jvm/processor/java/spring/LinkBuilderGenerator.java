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

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.querying.CamelCaseComponentNamingPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.querying.ComponentNamingPolicy;
import dev.daymor.ultimanexus.jvm.processor.common.querying.OperatorNaming;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.TransitionLinkEmitter;

/**
 * Generates a per-entity {@code <Entity>LinkBuilder} Spring
 * {@code @Component} that emits the canonical HATEOAS links for
 * the entity using direct string concatenation against a
 * per-request URL prefix.
 *
 * <p>
 * The builder is the framework's "Tier-3" link-emission path:
 * every link is assembled from compile-time-known string
 * fragments (the entity's REST collection path, IANA relation
 * constants, the ID segment) plus the per-request URL prefix the
 * generated controller resolves once via
 * {@code HateoasLinkContextResolver.currentRequestUrlPrefix()}
 * and threads through by value. There is no
 * {@code WebMvcLinkBuilder.linkTo(methodOn(...))} proxy, no
 * runtime reflection on {@code @RequestMapping}, and no
 * per-request bean lookup — the contributions list is fetched
 * once at construction from {@code
 * dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas.LinkContributionRegistry
 * LinkContributionRegistry} and cached as a {@code final} field.
 * </p>
 *
 * <p>
 * Generated only when the entity's
 * {@link QueryConfig#hateoasEnabled()} is {@code true} (driven by
 * {@code @Queryable(hateoas = true)}); the controller weave in
 * the next step constructor-injects this builder alongside the
 * resolver.
 * </p>
 *
 * {@snippet :
 *
 * LinkBuilderGenerator gen = new LinkBuilderGenerator(metadata, config, SecurityConfig.disabled(), "proc.Name");
 *
 * JavaFile file = gen.generate();
 *
 * // Produces, schematically:
 * // @Component
 * // public final class CompanyLinkBuilder {
 * //
 * //     private static final String COLLECTION_PATH = "/companies";
 * //     private static final String ID_SEGMENT = "/";
 * //     private static final String PAGE_QUERY = "?page=";
 * //     private static final String SIZE_QUERY = "&size=";
 * //
 * //     private final List<LinkContribution<UUID, CompanyEntity>> contributions;
 * //
 * //     public CompanyLinkBuilder(final LinkContributionRegistry registry) {
 * //         this.contributions = registry.contributionsFor(CompanyEntity.class);
 * //     }
 * //
 * //     public Link selfFor(final String urlPrefix, final UUID id) {
 * //         return Link.of(urlPrefix + COLLECTION_PATH + ID_SEGMENT + id, IanaLinkRelations.SELF);
 * //     }
 * //
 * //     public Link collectionTemplate(final String urlPrefix) {
 * //         return Link.of(urlPrefix + COLLECTION_PATH, IanaLinkRelations.COLLECTION);
 * //     }
 * //
 * //     public List<Link> pageLinks(final String urlPrefix, final int pageNumber, final int pageSize,
 * //             final int totalPages) {
 * //         // first / prev / next / last when applicable
 * //     }
 * //
 * //     public LinkBag contributedLinks(final CompanyEntity entity, final String urlPrefix) {
 * //         // iterate cached contributions, merge into LinkBag.builder()
 * //     }
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @see    QueryConfig#hateoasEnabled()
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.GodClass"
})
public final class LinkBuilderGenerator {

    /** Suffix appended to the source POJO's simple name to derive the generated builder class. */
    private static final String BUILDER_SUFFIX = "LinkBuilder";

    /** Field holding the cached per-entity contribution list. */
    private static final String CONTRIBUTIONS_FIELD = "contributions";

    /** Constructor / method parameter name for the registry. */
    private static final String REGISTRY_PARAM = "registry";

    /** Constructor / method parameter name for the per-request URL prefix. */
    private static final String URL_PREFIX_PARAM = "urlPrefix";

    /** Method parameter name for the entity instance. */
    private static final String ENTITY_PARAM = "entity";

    /** Method parameter name for the entity ID. */
    private static final String ID_PARAM = "id";

    /** Method parameter name for the current page number. */
    private static final String PAGE_NUMBER_PARAM = "pageNumber";

    /** Method parameter name for the page size. */
    private static final String PAGE_SIZE_PARAM = "pageSize";

    /** Method parameter name for the total page count. */
    private static final String TOTAL_PAGES_PARAM = "totalPages";

    /** Compile-time constant emitted as a field — the entity's REST collection path (e.g. {@code /companies}). */
    private static final String COLLECTION_PATH_FIELD = "COLLECTION_PATH";

    /** Compile-time constant — the {@code "/"} ID separator inserted between collection path and ID segment. */
    private static final String ID_SEGMENT_FIELD = "ID_SEGMENT";

    /** Compile-time constant — the {@code "?page="} prefix for offset-page navigation links. */
    private static final String PAGE_QUERY_FIELD = "PAGE_QUERY";

    /** Compile-time constant — the {@code "&size="} suffix for offset-page navigation links. */
    private static final String SIZE_QUERY_FIELD = "SIZE_QUERY";

    /** Compile-time constant — the URI Template Level 3 query-component for the entity's {@code search} link. */
    private static final String SEARCH_TEMPLATE_FIELD = "SEARCH_TEMPLATE";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** Shared {@link ComponentNamingPolicy} matching the convention {@code QueryRequestRecordGenerator} uses. */
    private static final ComponentNamingPolicy NAMING_POLICY = new CamelCaseComponentNamingPolicy();

    /** Shared JavaPoet template for the {@code LinkBag.builder()} variable declaration. */
    private static final String BAG_BUILDER_DECL = "final $T.Builder bagBuilder = $T.builder()";

    /** Shared JavaPoet template for the {@code return bagBuilder.build()} terminator. */
    private static final String RETURN_BAG_BUILD = "return bagBuilder.build()";

    /**
     * Shared JavaPoet template for the {@code bagBuilder.add(rel, urlPrefix + path + entity.getId() + suffix)} line.
     */
    private static final String COLLECTION_REL_ADD = "bagBuilder.add($S, $N + $S + $N.getId() + $S)";

    /** JavaPoet template fragment used by the prev/last guards in {@link #pageLinksMethod()}. */
    private static final String POSITIVE_GUARD = "if ($N > 0)";

    /** Package name shared by {@link #LIST_CLASS_NAME} and {@link #ARRAY_LIST_CLASS_NAME}. */
    private static final String JAVA_UTIL_PACKAGE = "java.util";

    /** Pre-built {@code java.util.List} class name used in the generated field type and {@code pageLinks} return. */
    private static final ClassName LIST_CLASS_NAME = ClassName.get(JAVA_UTIL_PACKAGE, "List");

    /** Pre-built {@code java.util.ArrayList} class name used to size the {@code pageLinks} accumulator. */
    private static final ClassName ARRAY_LIST_CLASS_NAME = ClassName.get(JAVA_UTIL_PACKAGE, "ArrayList");

    /**
     * Shared field + constructor-parameter name for the cached
     * {@link dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor}.
     */
    private static final String SECURITY_CONTEXT_ACCESSOR_NAME = "securityContextAccessor";

    /** Field holding the cached role-union set consulted by {@code canEdit()}. */
    private static final String EDIT_ROLES_FIELD = "EDIT_ROLES";

    /** Entity metadata — supplies package, simple name, ID type, and REST path. */
    private final EntityMetadata metadata;

    /** Query configuration — must have {@link QueryConfig#hateoasEnabled()} set. */
    private final QueryConfig config;

    /**
     * Resolved security configuration — drives whether the generated
     * builder carries a {@link dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor}
     * dependency and a {@code canEdit()} helper used by the controller
     * weave to gate {@code _links.edit} and PUT/PATCH/DELETE
     * affordances behind the current principal's role membership.
     */
    private final SecurityConfig securityConfig;

    /** Canonical processor name written to {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a new link-builder generator.
     *
     * @param entityMetadata   the entity metadata supplying the
     *                         package, simple name, ID type, and
     *                         REST collection path.
     * @param queryConfig      the query configuration; must have
     *                         {@link QueryConfig#hateoasEnabled()}
     *                         set.
     * @param resolvedSecurity the resolved security configuration;
     *                         when {@link SecurityConfig#enabled()}
     *                         is {@code true} the generator weaves
     *                         a {@code SecurityContextAccessor}
     *                         dependency and a {@code canEdit()}
     *                         helper that gates mutation-side links
     *                         and affordances by role membership.
     * @param canonicalName    the canonical processor name written
     *                         to {@code @Generated}.
     */
    public LinkBuilderGenerator(
        final EntityMetadata entityMetadata, final QueryConfig queryConfig, final SecurityConfig resolvedSecurity,
        final String canonicalName) {

        this.metadata = entityMetadata;
        this.config = queryConfig;
        this.securityConfig = resolvedSecurity;
        this.processorName = canonicalName;
    }

    /**
     * Generates the {@code <Entity>LinkBuilder} class as a
     * {@link JavaFile}.
     *
     * @return                       the generated Java file.
     * @throws IllegalStateException if {@link QueryConfig#hateoasEnabled()}
     *                               is {@code false}.
     */
    public JavaFile generate() {

        if (!config.hateoasEnabled()) {

            throw new IllegalStateException("QueryConfig.hateoasEnabled() must be true to generate the link builder");
        }
        final String sourceSimpleName = metadata.entitySimpleName();
        final String packageName = metadata.packageName();
        final ClassName domainClass = DomainTypes.domainOf(metadata);
        final TypeName idType = metadata.boxedIdType();
        final ParameterizedTypeName contributionType
            = ParameterizedTypeName.get(SpringHateoasClassNames.LINK_CONTRIBUTION, idType, domainClass);
        final ParameterizedTypeName contributionsField = ParameterizedTypeName.get(LIST_CLASS_NAME, contributionType);

        final TypeSpec.Builder type = TypeSpec.classBuilder(sourceSimpleName + BUILDER_SUFFIX)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(SpringClassNames.COMPONENT)
            .addAnnotation(generatedAnnotation())
            .addField(stringConstant(COLLECTION_PATH_FIELD, metadata.restPath()))
            .addField(stringConstant(ID_SEGMENT_FIELD, "/"))
            .addField(stringConstant(PAGE_QUERY_FIELD, "?page="))
            .addField(stringConstant(SIZE_QUERY_FIELD, "&size="));

        if (config.filterEnabled()) {

            type.addField(stringConstant(SEARCH_TEMPLATE_FIELD, buildSearchTemplate(config)));
        }
        final boolean securityEnabled = securityConfig.enabled();
        addEditRolesConstantIfEmittable(type, securityEnabled);
        type.addField(
            FieldSpec.builder(contributionsField, CONTRIBUTIONS_FIELD, Modifier.PRIVATE, Modifier.FINAL).build());
        addSecurityContextAccessorFieldIfEnabled(type, securityEnabled);
        type.addMethod(constructor(domainClass, securityEnabled))
            .addMethod(selfForMethod(idType))
            .addMethod(editForMethod(idType))
            .addMethod(collectionTemplateMethod())
            .addMethod(pageLinksMethod());
        addCanEditMethodIfEnabled(type, securityEnabled);

        if (config.filterEnabled()) {

            type.addMethod(searchTemplateMethod());
        }
        type.addMethod(contributedLinksMethod(domainClass));
        type.addMethod(relationshipLinksMethod(domainClass));
        type.addMethod(transitionLinksMethod(domainClass));

        return JavaFile.builder(packageName, type.build()).indent("    ").skipJavaLangImports(true).build();
    }

    private void addEditRolesConstantIfEmittable(final TypeSpec.Builder type, final boolean securityEnabled) {

        if (!securityEnabled) {

            return;
        }
        final Set<String> editRoles = editRoleUnion(securityConfig.roleMatrix());

        if (!editRoles.isEmpty()) {

            type.addField(editRolesConstant(editRoles));
        }
    }

    private static
        void addSecurityContextAccessorFieldIfEnabled(final TypeSpec.Builder type, final boolean securityEnabled) {

        if (securityEnabled) {

            type.addField(
                FieldSpec
                    .builder(SpringClassNames.SECURITY_CONTEXT_ACCESSOR, SECURITY_CONTEXT_ACCESSOR_NAME,
                        Modifier.PRIVATE, Modifier.FINAL)
                    .build());
        }
    }

    private void addCanEditMethodIfEnabled(final TypeSpec.Builder type, final boolean securityEnabled) {

        if (!securityEnabled) {

            return;
        }
        final boolean bareSecured = securityConfig.roleMatrix().isEmpty();
        final Set<String> editRoles = editRoleUnion(securityConfig.roleMatrix());
        type.addMethod(buildCanEditMethod(bareSecured, editRoles));
    }

    /**
     * Returns the union of write and effective-delete roles — the
     * role set that gates {@code _links.edit} and the PUT/PATCH/DELETE
     * affordances on {@code _links.self}. Preserves insertion order
     * so the generated literal is deterministic.
     *
     * @param  matrix the resolved role matrix.
     * @return        the role union; empty for the bare-{@code @Secured}
     *                shape (every list empty).
     */
    private static Set<String> editRoleUnion(final SecurityRoleMatrix matrix) {

        final Set<String> union = new LinkedHashSet<>(matrix.writeRoles());
        union.addAll(matrix.effectiveDeleteRoles());
        return union;
    }

    /**
     * Emits the {@code private static final Set<String> EDIT_ROLES = Set.of(...);}
     * constant carrying the deterministically-ordered role union the
     * {@code canEdit()} helper consults.
     *
     * @param  roles the role union.
     * @return       the field spec.
     */
    private static FieldSpec editRolesConstant(final Set<String> roles) {

        final ParameterizedTypeName setOfString
            = ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class));
        final CodeBlock.Builder initializer = CodeBlock.builder().add("$T.of(", SpringClassNames.SET);
        boolean first = true;

        for (final String role: roles) {

            if (!first) {

                initializer.add(", ");
            }
            initializer.add("$S", role);
            first = false;
        }
        initializer.add(")");
        return FieldSpec.builder(setOfString, EDIT_ROLES_FIELD, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer(initializer.build())
            .build();
    }

    /**
     * Builds the {@code canEdit()} helper consulted by the controller
     * weave at every link-emission site that points at a write
     * surface. Three shapes:
     * <ul>
     * <li>Bare {@code @Secured} (matrix empty): returns
     * {@code securityContextAccessor.currentPrincipal().isPresent()};</li>
     * <li>Non-uniform matrix: returns whether any role in {@link #EDIT_ROLES_FIELD}
     * matches {@code securityContextAccessor.hasRole(...)};</li>
     * <li>Matrix with empty write+delete (read-only @Secured): returns
     * {@code false} (no one may edit, suppress edit/affordances
     * for all principals).</li>
     * </ul>
     *
     * @param  bareSecured whether the security config has every role
     *                     list empty (bare-{@code @Secured} shape).
     * @param  editRoles   the resolved role union.
     * @return             the {@code canEdit()} method spec.
     */
    private static MethodSpec buildCanEditMethod(final boolean bareSecured, final Set<String> editRoles) {

        final MethodSpec.Builder builder
            = MethodSpec.methodBuilder("canEdit").addModifiers(Modifier.PUBLIC).returns(TypeName.BOOLEAN);

        if (bareSecured) {

            builder.addStatement("return this.$N.currentPrincipal().isPresent()", SECURITY_CONTEXT_ACCESSOR_NAME);
        } else if (editRoles.isEmpty()) {

            builder.addStatement("return false");
        } else {

            builder.addStatement("return $N.stream().anyMatch(this.$N::hasRole)", EDIT_ROLES_FIELD,
                SECURITY_CONTEXT_ACCESSOR_NAME);
        }
        return builder.build();
    }

    /**
     * Builds the URI Template Level 3 query-component string from
     * the entity's filter operators map. The result is the
     * {@code {?param1,param2,...}} portion appended to the
     * collection path at runtime.
     *
     * <p>
     * Component-name composition uses the same
     * {@link CamelCaseComponentNamingPolicy} that
     * {@code QueryRequestRecordGenerator} feeds into the
     * {@code {Entity}FilterRequest} record components, so the
     * template parameter names exactly match the wire-level query
     * parameters clients send.
     * </p>
     *
     * @param  queryConfig the resolved query configuration (must
     *                     have {@link QueryConfig#filterEnabled()}
     *                     set).
     * @return             the URI Template query-component (e.g.
     *                     {@code "{?nameEq,nameLike,nameStartsWith}"}),
     *                     or empty when no filter parameters
     *                     resolved.
     */
    private static String buildSearchTemplate(final QueryConfig queryConfig) {

        final StringBuilder out = new StringBuilder("{?");
        boolean first = true;

        for (final Map.Entry<String, Set<String>> entry: queryConfig.operatorsByField().entrySet()) {

            for (final String operator: entry.getValue()) {

                if (!first) {

                    out.append(',');
                }
                out.append(NAMING_POLICY.componentName(entry.getKey(), OperatorNaming.pascal(operator)));
                first = false;
            }
        }

        if (first) {

            return "";
        }
        out.append('}');
        return out.toString();
    }

    private static FieldSpec stringConstant(final String name, final String value) {

        return FieldSpec.builder(ClassName.get(String.class), name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer("$S", value)
            .build();
    }

    private MethodSpec constructor(final ClassName domainClass, final boolean securityEnabled) {

        final MethodSpec.Builder builder = MethodSpec.constructorBuilder()
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec
                .builder(SpringHateoasClassNames.LINK_CONTRIBUTION_REGISTRY, REGISTRY_PARAM, Modifier.FINAL)
                .build());

        if (securityEnabled) {

            builder.addParameter(ParameterSpec
                .builder(SpringClassNames.SECURITY_CONTEXT_ACCESSOR, SECURITY_CONTEXT_ACCESSOR_NAME, Modifier.FINAL)
                .build());
        }
        builder.addStatement("this.$N = $N.contributionsFor($T.class)", CONTRIBUTIONS_FIELD, REGISTRY_PARAM,
            domainClass);

        if (securityEnabled) {

            builder.addStatement("this.$N = $N", SECURITY_CONTEXT_ACCESSOR_NAME, SECURITY_CONTEXT_ACCESSOR_NAME);
        }
        return builder.build();
    }

    private MethodSpec selfForMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("selfFor")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.HATEOAS_LINK)
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(idType, ID_PARAM, Modifier.FINAL).build())
            .addStatement("return $T.of($N + $N + $N + $N, $T.SELF)", SpringHateoasClassNames.HATEOAS_LINK,
                URL_PREFIX_PARAM, COLLECTION_PATH_FIELD, ID_SEGMENT_FIELD, ID_PARAM,
                SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .build();
    }

    private MethodSpec collectionTemplateMethod() {

        return MethodSpec.methodBuilder("collectionTemplate")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.HATEOAS_LINK)
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build())
            .addStatement("return $T.of($N + $N, $T.COLLECTION)", SpringHateoasClassNames.HATEOAS_LINK,
                URL_PREFIX_PARAM, COLLECTION_PATH_FIELD, SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .build();
    }

    private MethodSpec editForMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("editFor")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.HATEOAS_LINK)
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(idType, ID_PARAM, Modifier.FINAL).build())
            .addStatement("return $T.of($N + $N + $N + $N, $T.EDIT)", SpringHateoasClassNames.HATEOAS_LINK,
                URL_PREFIX_PARAM, COLLECTION_PATH_FIELD, ID_SEGMENT_FIELD, ID_PARAM,
                SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .build();
    }

    private MethodSpec searchTemplateMethod() {

        return MethodSpec.methodBuilder("searchTemplate")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.HATEOAS_LINK)
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build())
            .addStatement("return $T.of($N + $N + $N, $T.SEARCH)", SpringHateoasClassNames.HATEOAS_LINK,
                URL_PREFIX_PARAM, COLLECTION_PATH_FIELD, SEARCH_TEMPLATE_FIELD,
                SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .build();
    }

    // Numbered from 1 like the ?page= the server reads: links counted from 0 sent "first" to a page the
    // server refuses and "last" to the page before the last.
    private MethodSpec pageLinksMethod() {

        final ParameterizedTypeName returnType
            = ParameterizedTypeName.get(LIST_CLASS_NAME, SpringHateoasClassNames.HATEOAS_LINK);
        return MethodSpec.methodBuilder("pageLinks")
            .addModifiers(Modifier.PUBLIC)
            .returns(returnType)
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(TypeName.INT, PAGE_NUMBER_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(TypeName.INT, PAGE_SIZE_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(TypeName.INT, TOTAL_PAGES_PARAM, Modifier.FINAL).build())
            .addStatement("final $T<$T> links = new $T<>(4)", returnType.rawType, SpringHateoasClassNames.HATEOAS_LINK,
                ARRAY_LIST_CLASS_NAME)
            .addStatement("links.add($T.of($N + $N + 1 + $N + $N, $T.FIRST))", SpringHateoasClassNames.HATEOAS_LINK,
                URL_PREFIX_PARAM, PAGE_QUERY_FIELD, SIZE_QUERY_FIELD, PAGE_SIZE_PARAM,
                SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .beginControlFlow("if ($N > 1)", PAGE_NUMBER_PARAM)
            .addStatement("links.add($T.of($N + $N + ($N - 1) + $N + $N, $T.PREV))",
                SpringHateoasClassNames.HATEOAS_LINK, URL_PREFIX_PARAM, PAGE_QUERY_FIELD, PAGE_NUMBER_PARAM,
                SIZE_QUERY_FIELD, PAGE_SIZE_PARAM, SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .endControlFlow()
            .beginControlFlow("if ($N < $N)", PAGE_NUMBER_PARAM, TOTAL_PAGES_PARAM)
            .addStatement("links.add($T.of($N + $N + ($N + 1) + $N + $N, $T.NEXT))",
                SpringHateoasClassNames.HATEOAS_LINK, URL_PREFIX_PARAM, PAGE_QUERY_FIELD, PAGE_NUMBER_PARAM,
                SIZE_QUERY_FIELD, PAGE_SIZE_PARAM, SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .endControlFlow()
            .beginControlFlow(POSITIVE_GUARD, TOTAL_PAGES_PARAM)
            .addStatement("links.add($T.of($N + $N + $N + $N + $N, $T.LAST))", SpringHateoasClassNames.HATEOAS_LINK,
                URL_PREFIX_PARAM, PAGE_QUERY_FIELD, TOTAL_PAGES_PARAM, SIZE_QUERY_FIELD, PAGE_SIZE_PARAM,
                SpringHateoasClassNames.IANA_LINK_RELATIONS)
            .endControlFlow()
            .addStatement("return links")
            .build();
    }

    private MethodSpec contributedLinksMethod(final ClassName domainClass) {

        final ClassName linkContribution = SpringHateoasClassNames.LINK_CONTRIBUTION;
        final ParameterizedTypeName loopType
            = ParameterizedTypeName.get(linkContribution, metadata.boxedIdType(), domainClass);
        return MethodSpec.methodBuilder("contributedLinks")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.LINK_BAG)
            .addParameter(ParameterSpec.builder(domainClass, ENTITY_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build())
            .beginControlFlow("if (this.$N.isEmpty())", CONTRIBUTIONS_FIELD)
            .addStatement("return $T.empty()", SpringHateoasClassNames.LINK_BAG)
            .endControlFlow()
            .addStatement(BAG_BUILDER_DECL, SpringHateoasClassNames.LINK_BAG, SpringHateoasClassNames.LINK_BAG)
            .beginControlFlow("for (final $T contribution : this.$N)", loopType, CONTRIBUTIONS_FIELD)
            .addStatement("final $T contributed = contribution.contribute($N, $N)", SpringHateoasClassNames.LINK_BAG,
                ENTITY_PARAM, URL_PREFIX_PARAM)
            .beginControlFlow("for (final $T.LinkEntry linkEntry : contributed.entries())",
                SpringHateoasClassNames.LINK_BAG)
            .addStatement("bagBuilder.add(linkEntry.relation(), linkEntry.href())")
            .endControlFlow()
            .endControlFlow()
            .addStatement(RETURN_BAG_BUILD)
            .build();
    }

    private MethodSpec relationshipLinksMethod(final ClassName domainClass) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("relationshipLinks")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.LINK_BAG)
            .addParameter(ParameterSpec.builder(domainClass, ENTITY_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build());
        method.addStatement(BAG_BUILDER_DECL, SpringHateoasClassNames.LINK_BAG, SpringHateoasClassNames.LINK_BAG);

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!property.isRelationship()) {

                continue;
            }
            emitRelationshipLink(method, property);
        }
        method.addStatement(RETURN_BAG_BUILD);
        return method.build();
    }

    /**
     * Generates {@code transitionLinks(entity, urlPrefix)} — one
     * {@code _links.<event>} affordance per event legal from the entity's
     * current lifecycle state.
     *
     * <p>
     * Each link points at the event's transition sub-resource
     * ({@code <urlPrefix><collection>/<id>/<event>}), so a client reads the
     * representation and follows only the transitions the current state
     * permits — illegal events are simply absent. The legal set is decided
     * by a {@code switch} over the state enum built from the
     * {@code @Transition} graph at generation time; an entity with no state
     * machine returns an empty bag.
     * </p>
     *
     * @param  domainClass the entity domain type carrying the state getter.
     * @return             the {@code transitionLinks} method.
     */
    private MethodSpec transitionLinksMethod(final ClassName domainClass) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder("transitionLinks")
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringHateoasClassNames.LINK_BAG)
            .addParameter(ParameterSpec.builder(domainClass, ENTITY_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(ClassName.get(String.class), URL_PREFIX_PARAM, Modifier.FINAL).build());
        method.addStatement(BAG_BUILDER_DECL, SpringHateoasClassNames.LINK_BAG, SpringHateoasClassNames.LINK_BAG);

        if (metadata.hasStateMachine()) {

            new TransitionLinkEmitter(metadata, ENTITY_PARAM, URL_PREFIX_PARAM, COLLECTION_PATH_FIELD, ID_SEGMENT_FIELD)
                .emitInto(method);
        }
        method.addStatement(RETURN_BAG_BUILD);
        return method.build();
    }

    private void emitRelationshipLink(final MethodSpec.Builder method, final PropertyDescriptor property) {

        final RelationshipDescriptor rel = property.relationship();

        if (rel == null || !rel.hateoasLink()) {

            return;
        }

        if (rel.isToOne() && rel.find()) {

            emitSingularRelationshipLink(method, property, rel);
        } else if (rel.isCollection() && rel.link()) {

            emitCollectionRelationshipLink(method, property, rel);
        }
    }

    private void emitSingularRelationshipLink(
        final MethodSpec.Builder method, final PropertyDescriptor property, final RelationshipDescriptor rel) {

        final String fieldName = property.fieldName();
        final String accessor = relationshipAccessor(fieldName);
        final String targetRestPath = rel.targetRestPath();
        method.beginControlFlow("if ($N.$N() != null)", ENTITY_PARAM, accessor);
        method.addStatement("bagBuilder.add($S, $N + $S + $N.$N().getId())", fieldName, URL_PREFIX_PARAM,
            targetRestPath + "/", ENTITY_PARAM, accessor);
        method.endControlFlow();
    }

    private String relationshipAccessor(final String fieldName) {

        if (usesRecordAccessors()) {

            return fieldName;
        }
        return "get" + NamingConventions.capitalize(fieldName);
    }

    // The builder reads the domain type, which is the source record only when no model is generated for
    // it; a generated model, like the entity, exposes bean getters.
    private boolean usesRecordAccessors() {

        return metadata.sourceKind() == SourceKind.RECORD
            && DomainTypes.domainOf(metadata).equals(metadata.sourceTypeName());
    }

    private void emitCollectionRelationshipLink(
        final MethodSpec.Builder method, final PropertyDescriptor property, final RelationshipDescriptor rel) {

        final String fieldName = property.fieldName();
        final String targetRestPath = rel.targetRestPath();
        final String collectionPath = metadata.restPath() + "/";
        method.addStatement(COLLECTION_REL_ADD, fieldName, URL_PREFIX_PARAM, collectionPath, ENTITY_PARAM,
            targetRestPath);

        if (rel.count()) {

            method.addStatement(COLLECTION_REL_ADD, fieldName + "Count", URL_PREFIX_PARAM, collectionPath, ENTITY_PARAM,
                targetRestPath + "/count");
        }
    }

    private AnnotationSpec generatedAnnotation() {

        return AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build();
    }
}
