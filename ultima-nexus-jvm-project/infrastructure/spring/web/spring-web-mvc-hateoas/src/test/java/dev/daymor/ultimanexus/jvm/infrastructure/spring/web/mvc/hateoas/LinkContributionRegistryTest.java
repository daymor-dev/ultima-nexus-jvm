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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkBag;
import dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkContribution;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LinkContributionRegistryTest {

    /** Sample entity URL prefix the test contributions echo into the link bag. */
    private static final String URL_PREFIX = "https://api.example.test";

    /** Generated URL the {@link DepartmentLinkContribution} adds for any department-shaped entity. */
    private static final String DEPARTMENT_HREF = URL_PREFIX + "/departments/extra";

    /** Generated URL the {@link CompanyLinkContribution} adds for any company-shaped entity. */
    private static final String COMPANY_HREF = URL_PREFIX + "/companies/extra";

    /** Generated URL the second company contribution adds, asserting both contributions land in lookup order. */
    private static final String COMPANY_AUDIT_HREF = URL_PREFIX + "/companies/audit";

    /** Relation name shared by the per-entity contributions; extracted to satisfy MultipleStringLiterals. */
    private static final String EXTRA_RELATION = "extra";

    @Test
    void shouldGroupContributionsByDeclaredEntityClass() {

        final CompanyLinkContribution companyContribution = new CompanyLinkContribution();
        final DepartmentLinkContribution departmentContribution = new DepartmentLinkContribution();

        final LinkContributionRegistry registry
            = new LinkContributionRegistry(List.of(companyContribution, departmentContribution));

        assertThat(registry.size()).isEqualTo(2);
        assertThat(registry.isEmpty()).isFalse();
        assertThat(registry.<UUID, Company>contributionsFor(Company.class)).containsExactly(companyContribution);
        assertThat(registry.<UUID, Department>contributionsFor(Department.class))
            .containsExactly(departmentContribution);
    }

    @Test
    void shouldReturnEmptyListWhenNoContributionTargetsTheRequestedEntityClass() {

        final LinkContributionRegistry registry = new LinkContributionRegistry(List.of(new CompanyLinkContribution()));

        assertThat(registry.<UUID, Department>contributionsFor(Department.class)).isEmpty();
    }

    @Test
    void shouldReturnEmptyListWhenRegistryHoldsNoContributions() {

        final LinkContributionRegistry registry = new LinkContributionRegistry(List.of());

        assertThat(registry.size()).isZero();
        assertThat(registry.isEmpty()).isTrue();
        assertThat(registry.<UUID, Company>contributionsFor(Company.class)).isEmpty();
    }

    @Test
    void shouldPreserveInsertionOrderForMultipleContributionsOnTheSameEntity() {

        final CompanyLinkContribution first = new CompanyLinkContribution();
        final CompanyAuditContribution second = new CompanyAuditContribution();

        final LinkContributionRegistry registry = new LinkContributionRegistry(List.of(first, second));
        final List<LinkContribution<UUID, Company>> resolved = registry.<UUID, Company>contributionsFor(Company.class);

        assertThat(resolved).containsExactly(first, second);
    }

    @Test
    void shouldCacheLookupsAcrossRepeatedCallsOnTheSameEntityClass() {

        final LinkContributionRegistry registry = new LinkContributionRegistry(List.of(new CompanyLinkContribution()));

        final List<LinkContribution<UUID, Company>> firstCall = registry.<UUID, Company>contributionsFor(Company.class);
        final List<LinkContribution<UUID, Company>> secondCall
            = registry.<UUID, Company>contributionsFor(Company.class);

        assertThat(secondCall).isSameAs(firstCall);
    }

    @Test
    void shouldHonourSupertypeContributionsWhenLookingUpSubclass() {

        final SupertypeLinkContribution baseContribution = new SupertypeLinkContribution();

        final LinkContributionRegistry registry = new LinkContributionRegistry(List.of(baseContribution));
        final List<? extends LinkContribution<?, ?>> resolved = registry.<UUID, Company>contributionsFor(Company.class);

        assertThat(resolved).hasSize(1).first().isSameAs(baseContribution);
    }

    @Test
    void shouldOrderExactTypeContributionsBeforeSupertypeContributions() {

        final CompanyLinkContribution exactContribution = new CompanyLinkContribution();
        final SupertypeLinkContribution supertypeContribution = new SupertypeLinkContribution();

        final LinkContributionRegistry registry
            = new LinkContributionRegistry(List.of(supertypeContribution, exactContribution));
        final List<? extends LinkContribution<?, ?>> resolved = registry.<UUID, Company>contributionsFor(Company.class);

        assertThat(resolved).hasSize(2);
        assertThat(resolved.get(0)).isSameAs(exactContribution);
        assertThat(resolved.get(1)).isSameAs(supertypeContribution);
    }

    @Test
    void shouldRejectRawTypedContributionsAtConstructionTime() {

        final LinkContribution<?, ?> rawContribution = new RawTypedContribution();
        final List<LinkContribution<?, ?>> contributions = List.of(rawContribution);

        assertThatThrownBy(() -> new LinkContributionRegistry(contributions)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("Cannot resolve the entity type");
    }

    @Test
    void shouldRejectNullContributionCollection() {

        assertThatThrownBy(() -> new LinkContributionRegistry(null)).isInstanceOf(NullPointerException.class)
            .hasMessage("contributions");
    }

    @Test
    void shouldRejectNullEntityClassLookup() {

        final LinkContributionRegistry registry = new LinkContributionRegistry(List.of());

        assertThatThrownBy(() -> registry.contributionsFor(null)).isInstanceOf(NullPointerException.class)
            .hasMessage("entityClass");
    }

    private abstract static class AbstractTestEntity implements Identifiable<UUID> {

        private static final long serialVersionUID = 1L;

        /** Stable identifier the test contributions thread through their fake link emission. */
        private final UUID id;

        protected AbstractTestEntity(final UUID id) {

            this.id = id;
        }

        @Override
        public @Nullable UUID getId() {

            return id;
        }

        @Override
        public int compareTo(final Identifiable<UUID> other) {

            return id.compareTo(other.getId());
        }

        @Override
        public boolean equals(final @Nullable Object other) {

            if (this == other) {

                return true;
            }

            if (!(other instanceof final AbstractTestEntity that)) {

                return false;
            }
            return getClass().equals(other.getClass()) && Objects.equals(id, that.id);
        }

        @Override
        public int hashCode() {

            return Objects.hash(getClass(), id);
        }
    }

    private static final class Company extends AbstractTestEntity {

        private static final long serialVersionUID = 1L;

        Company(final UUID id) {

            super(id);
        }
    }

    private static final class Department extends AbstractTestEntity {

        private static final long serialVersionUID = 1L;

        Department(final UUID id) {

            super(id);
        }
    }

    private static final class CompanyLinkContribution implements LinkContribution<UUID, Company> {

        @Override
        public LinkBag contribute(final Company entity, final String urlPrefix) {

            return LinkBag.builder().add(EXTRA_RELATION, COMPANY_HREF).build();
        }
    }

    private static final class CompanyAuditContribution implements LinkContribution<UUID, Company> {

        @Override
        public LinkBag contribute(final Company entity, final String urlPrefix) {

            return LinkBag.builder().add("audit", COMPANY_AUDIT_HREF).build();
        }
    }

    private static final class DepartmentLinkContribution implements LinkContribution<UUID, Department> {

        @Override
        public LinkBag contribute(final Department entity, final String urlPrefix) {

            return LinkBag.builder().add(EXTRA_RELATION, DEPARTMENT_HREF).build();
        }
    }

    private static final class SupertypeLinkContribution implements LinkContribution<UUID, AbstractTestEntity> {

        @Override
        public LinkBag contribute(final AbstractTestEntity entity, final String urlPrefix) {

            return LinkBag.builder().add("base", URL_PREFIX + "/base").build();
        }
    }

    @SuppressWarnings({
        "unchecked", "rawtypes"
    })
    private static final class RawTypedContribution implements LinkContribution {

        @Override
        public LinkBag contribute(final Identifiable entity, final String urlPrefix) {

            return LinkBag.empty();
        }
    }
}
