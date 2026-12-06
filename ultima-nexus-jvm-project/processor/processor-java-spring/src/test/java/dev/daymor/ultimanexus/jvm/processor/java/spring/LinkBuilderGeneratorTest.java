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

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link LinkBuilderGenerator} verifying the
 * generated {@code <Entity>LinkBuilder} class structure.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LinkBuilderGeneratorTest {

    /** Hateoas-enabled query config used by every passing case. */
    private static final QueryConfig HATEOAS_ENABLED
        = new QueryConfig(GeneratorTestHelper.PACKAGE_NAME, GeneratorTestHelper.ENTITY_NAME, List.of(), List.of(),
            List.of(), false, false, false, Set.of(), Set.of(), true, false, false);

    /** Hateoas-disabled query config used to assert the precondition fires. */
    private static final QueryConfig HATEOAS_DISABLED = QueryConfig.disabled();

    /** Relationship field name used by the accessor-style matrix cases. */
    private static final String SUPPLIER_FIELD = "supplier";

    /** Bean-accessor relationship null-guard fragment shared by the SAME + interface-source cases. */
    private static final String BEAN_NULL_GUARD = "if (entity.getSupplier() != null)";

    /** Bean-accessor related-id fragment shared by the SAME + interface-source cases. */
    private static final String BEAN_RELATED_ID = "entity.getSupplier().getId()";

    /** Domain-typed {@code relationshipLinks} signature shared by the SPLIT-mode cases. */
    private static final String DOMAIN_REL_LINKS_SIGNATURE
        = "relationshipLinks(final Company entity, final String urlPrefix)";

    /** Shared {@code canEdit()} method signature asserted by the security cases. */
    private static final String CAN_EDIT_METHOD = "public boolean canEdit()";

    /** Shared {@code USER} role literal used across multiple security fixtures. */
    private static final String ROLE_USER = "USER";

    /** Name of the generated {@code EDIT_ROLES} constant — asserted absent in zero-role cases. */
    private static final String EDIT_ROLES_FIELD = "EDIT_ROLES";

    private static String generate(final QueryConfig config) {

        return generate(config, SecurityConfig.disabled());
    }

    private static String generate(final QueryConfig config, final SecurityConfig security) {

        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all());
        final JavaFile file
            = new LinkBuilderGenerator(meta, config, security, GeneratorTestHelper.PROCESSOR_NAME).generate();
        return file.toString();
    }

    @Test
    void shouldGenerateFinalComponentClassWithExpectedName() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).contains("public final class CompanyLinkBuilder");
        assertThat(code).contains("@Component");
        assertThat(code).contains("@Generated(\"" + GeneratorTestHelper.PROCESSOR_NAME + "\")");
    }

    @Test
    void shouldDeclareCompileTimeStringConstantsForPathFragments() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).contains("private static final String COLLECTION_PATH = \"/companies\"");
        assertThat(code).contains("private static final String ID_SEGMENT = \"/\"");
        assertThat(code).contains("private static final String PAGE_QUERY = \"?page=\"");
        assertThat(code).contains("private static final String SIZE_QUERY = \"&size=\"");
    }

    @Test
    void shouldCacheRegistryLookupInTheConstructor() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).contains("private final List<LinkContribution<UUID, CompanyEntity>> contributions");
        assertThat(code).contains("public CompanyLinkBuilder(final LinkContributionRegistry registry)");
        assertThat(code).contains("this.contributions = registry.contributionsFor(CompanyEntity.class)");
    }

    @Test
    void shouldEmitSelfForUsingDirectStringConcatenation() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).contains("public Link selfFor(final String urlPrefix, final UUID id)");
        assertThat(code)
            .contains("return Link.of(urlPrefix + COLLECTION_PATH + ID_SEGMENT + id, IanaLinkRelations.SELF)");
    }

    @Test
    void shouldEmitCollectionTemplateUsingDirectStringConcatenation() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).contains("public Link collectionTemplate(final String urlPrefix)");
        assertThat(code).contains("return Link.of(urlPrefix + COLLECTION_PATH, IanaLinkRelations.COLLECTION)");
    }

    @Test
    void shouldEmitPageLinksWithBoundaryGuards() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).contains("public List<Link> pageLinks(final String urlPrefix, final int pageNumber");
        assertThat(code).contains("final int pageSize");
        assertThat(code).contains("final int totalPages");
        assertThat(code).contains("IanaLinkRelations.FIRST");
        assertThat(code).contains("IanaLinkRelations.PREV");
        assertThat(code).contains("IanaLinkRelations.NEXT");
        assertThat(code).contains("IanaLinkRelations.LAST");
        assertThat(code).contains("if (pageNumber > 1)");
        assertThat(code).contains("if (pageNumber < totalPages)");
    }

    @Test
    void shouldNumberPageLinksFromOneLikeThePageParameter() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).as("first names page 1, the page the server starts from")
            .contains("urlPrefix + PAGE_QUERY + 1 + SIZE_QUERY + pageSize, IanaLinkRelations.FIRST");
        assertThat(code).as("last names the last page itself, not the one before it")
            .contains("urlPrefix + PAGE_QUERY + totalPages + SIZE_QUERY + pageSize, IanaLinkRelations.LAST");
    }

    @Test
    void shouldEmitContributedLinksThatIteratesCachedContributions() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code)
            .contains("public LinkBag contributedLinks(final CompanyEntity entity, final String urlPrefix)");
        assertThat(code).contains("if (this.contributions.isEmpty())");
        assertThat(code).contains("return LinkBag.empty()");
        assertThat(code)
            .contains("for (final LinkContribution<UUID, CompanyEntity> contribution : this.contributions)");
        assertThat(code).contains("contribution.contribute(entity, urlPrefix)");
        assertThat(code).contains("bagBuilder.add(linkEntry.relation(), linkEntry.href())");
    }

    @Test
    void shouldNotEmitWebMvcLinkBuilderProxyOrMethodOn() {

        final String code = generate(HATEOAS_ENABLED);

        assertThat(code).doesNotContain("WebMvcLinkBuilder");
        assertThat(code).doesNotContain("methodOn(");
        assertThat(code).doesNotContain("linkTo(");
    }

    @Test
    void shouldRejectGenerationWhenHateoasDisabled() {

        assertThatThrownBy(() -> generate(HATEOAS_DISABLED)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("hateoasEnabled");
    }

    @Test
    void shouldTypeBuilderToEntityAndUseBeanAccessorInSameMode() {

        final EntityMetadata meta = GeneratorTestHelper.metadata(CrudOperationSet.all(),
            List.of(GeneratorTestHelper.manyToOneProperty(SUPPLIER_FIELD, true)), SourceKind.RECORD);
        final String code = new LinkBuilderGenerator(meta, HATEOAS_ENABLED, SecurityConfig.disabled(),
            GeneratorTestHelper.PROCESSOR_NAME).generate().toString();

        assertThat(code).contains("relationshipLinks(final CompanyEntity entity, final String urlPrefix)");
        assertThat(code).contains(BEAN_NULL_GUARD);
        assertThat(code).contains(BEAN_RELATED_ID);
    }

    @Test
    void shouldTypeBuilderToDomainAndUseRecordAccessorInSplitModeWithRecordSource() {

        final EntityMetadata meta = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(),
            List.of(GeneratorTestHelper.manyToOneProperty(SUPPLIER_FIELD, true)), SourceKind.RECORD);
        final String code = new LinkBuilderGenerator(meta, HATEOAS_ENABLED, SecurityConfig.disabled(),
            GeneratorTestHelper.PROCESSOR_NAME).generate().toString();

        assertThat(code).contains(DOMAIN_REL_LINKS_SIGNATURE);
        assertThat(code).contains("if (entity.supplier() != null)");
        assertThat(code).contains("entity.supplier().getId()");
        assertThat(code).contains("LinkContribution<UUID, Company>");
    }

    @Test
    void shouldEmitNoSecurityFieldOrCanEditWhenSecurityDisabled() {

        final String code = generate(HATEOAS_ENABLED, SecurityConfig.disabled());

        assertThat(code).doesNotContain("securityContextAccessor");
        assertThat(code).doesNotContain("canEdit");
        assertThat(code).doesNotContain(EDIT_ROLES_FIELD);
    }

    @Test
    void shouldEmitCanEditAsAuthenticatedCheckForBareSecured() {

        final String code = generate(HATEOAS_ENABLED, SecurityConfig.bare());

        assertThat(code).contains("private final SecurityContextAccessor securityContextAccessor");
        assertThat(code).contains("public CompanyLinkBuilder(final LinkContributionRegistry registry");
        assertThat(code).contains("final SecurityContextAccessor securityContextAccessor)");
        assertThat(code).contains("this.securityContextAccessor = securityContextAccessor");
        assertThat(code).contains(CAN_EDIT_METHOD);
        assertThat(code).contains("return this.securityContextAccessor.currentPrincipal().isPresent()");
        assertThat(code).doesNotContain(EDIT_ROLES_FIELD);
    }

    @Test
    void shouldEmitCanEditWithRoleUnionWhenWriteAndDeleteRolesAreConfigured() {

        final SecurityConfig security = new SecurityConfig(true,
            new SecurityRoleMatrix(List.of(ROLE_USER), List.of("ADMIN"), List.of("SUPERADMIN")),
            SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());

        final String code = generate(HATEOAS_ENABLED, security);

        assertThat(code).contains("private static final Set<String> EDIT_ROLES = Set.of(\"ADMIN\", \"SUPERADMIN\")");
        assertThat(code).contains("return EDIT_ROLES.stream().anyMatch(this.securityContextAccessor::hasRole)");
    }

    @Test
    void shouldEmitCanEditReturnsFalseWhenWriteAndDeleteAreReadOnlySecured() {

        final SecurityConfig security
            = new SecurityConfig(true, new SecurityRoleMatrix(List.of(ROLE_USER), List.of(), List.of()),
                SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());

        final String code = generate(HATEOAS_ENABLED, security);

        assertThat(code).contains(CAN_EDIT_METHOD);
        assertThat(code).contains("return false");
    }

    @Test
    void shouldTypeBuilderToDomainAndUseBeanAccessorInSplitModeWithInterfaceSource() {

        final EntityMetadata meta = GeneratorTestHelper.splitMetadata(CrudOperationSet.all(),
            List.of(GeneratorTestHelper.manyToOneProperty(SUPPLIER_FIELD, true)), SourceKind.INTERFACE);
        final String code = new LinkBuilderGenerator(meta, HATEOAS_ENABLED, SecurityConfig.disabled(),
            GeneratorTestHelper.PROCESSOR_NAME).generate().toString();

        assertThat(code).contains(DOMAIN_REL_LINKS_SIGNATURE);
        assertThat(code).contains(BEAN_NULL_GUARD);
        assertThat(code).contains(BEAN_RELATED_ID);
    }
}
