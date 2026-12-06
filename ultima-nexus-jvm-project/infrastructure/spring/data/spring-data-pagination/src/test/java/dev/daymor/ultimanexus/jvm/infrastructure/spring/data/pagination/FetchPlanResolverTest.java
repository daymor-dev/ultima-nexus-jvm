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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.pagination;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.Metamodel;
import jakarta.persistence.metamodel.PluralAttribute;
import jakarta.persistence.metamodel.SingularAttribute;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.doReturn;

/**
 * Unit tests for {@link FetchPlanResolver} validation behaviour:
 * empty plan short-circuit, dotted-path resolution, multiple-bag
 * fetch rejection, and unknown-attribute rejection.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class FetchPlanResolverTest {

    /** Sample relationship attribute name. */
    private static final String COMPANY = "company";

    /** Sample first collection attribute name. */
    private static final String TAGS = "tags";

    /** Sample second collection attribute name. */
    private static final String DEPARTMENTS = "departments";

    /** Stand-in entity class used as the resolver target. */
    private static final Class<SampleEntity> ENTITY_CLASS = SampleEntity.class;

    /** Sample unknown attribute name asserted on rejection paths. */
    private static final String GHOST = "ghost";

    /** Sample dotted-path suffix asserted on the dotted-path case. */
    private static final String DOT_ADDRESS = ".address";

    /** The mocked entity-manager factory. */
    @Mock
    private EntityManagerFactory entityManagerFactory;

    /** The mocked entity manager. */
    @Mock
    private EntityManager entityManager;

    /** The mocked JPA metamodel. */
    @Mock
    private Metamodel metamodel;

    /** The mocked JPA entity-type descriptor. */
    @Mock
    private EntityType<SampleEntity> entityType;

    /** The resolver under test. */
    private FetchPlanResolver resolver;

    @BeforeEach
    void setUp() {

        resolver = new FetchPlanResolver(entityManagerFactory);
    }

    @Test
    void shouldReturnEmptySetWhenPlanIsEmpty() {

        assertThat(resolver.resolve(ENTITY_CLASS, FetchPlan.empty())).isEmpty();
    }

    @Test
    void shouldResolveSinglePathWhenAttributeKnown() {

        final SingularAttribute<?, ?> companyAttr = singularAttribute();
        wireMetamodel();
        doReturn(companyAttr).when(entityType).getAttribute(COMPANY);

        assertThat(resolver.resolve(ENTITY_CLASS, FetchPlan.of(COMPANY))).containsExactly(COMPANY);
    }

    @Test
    void shouldRejectMultipleCollectionTopLevelPaths() {

        final PluralAttribute<?, ?, ?> tagsAttr = pluralAttribute(PluralAttribute.CollectionType.SET);
        final PluralAttribute<?, ?, ?> deptsAttr = pluralAttribute(PluralAttribute.CollectionType.LIST);
        wireMetamodel();
        doReturn(tagsAttr).when(entityType).getAttribute(TAGS);
        doReturn(deptsAttr).when(entityType).getAttribute(DEPARTMENTS);

        assertThatThrownBy(() -> resolver.resolve(ENTITY_CLASS, FetchPlan.of(TAGS, DEPARTMENTS)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("multiple collection-typed expand paths");
    }

    @Test
    void shouldAllowSingleCollectionTopLevelPath() {

        final PluralAttribute<?, ?, ?> tagsAttr = pluralAttribute(PluralAttribute.CollectionType.SET);
        wireMetamodel();
        doReturn(tagsAttr).when(entityType).getAttribute(TAGS);

        assertThat(resolver.resolve(ENTITY_CLASS, FetchPlan.of(TAGS))).containsExactly(TAGS);
    }

    @Test
    void shouldRejectUnknownAttributeWithInvalidInputException() {

        wireMetamodel();
        willThrow(new IllegalArgumentException("unknown")).given(entityType).getAttribute(GHOST);

        assertThatThrownBy(() -> resolver.resolve(ENTITY_CLASS, FetchPlan.of(GHOST)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("unknown expand attribute 'ghost'");
    }

    @Test
    void shouldUseFirstSegmentForDottedPathWhenCheckingCollectionGuard() {

        final SingularAttribute<?, ?> companyAttr = singularAttribute();
        wireMetamodel();
        doReturn(companyAttr).when(entityType).getAttribute(COMPANY);

        assertThat(resolver.resolve(ENTITY_CLASS, FetchPlan.of(COMPANY + DOT_ADDRESS)))
            .containsExactly(COMPANY + DOT_ADDRESS);
    }

    private void wireMetamodel() {

        given(entityManagerFactory.createEntityManager()).willReturn(entityManager);
        given(entityManager.getMetamodel()).willReturn(metamodel);
        given(metamodel.entity(ENTITY_CLASS)).willReturn(entityType);
    }

    private static SingularAttribute<?, ?> singularAttribute() {

        final SingularAttribute<?, ?> attr = Mockito.mock(SingularAttribute.class);
        given(attr.isCollection()).willReturn(false);
        return attr;
    }

    private static PluralAttribute<?, ?, ?> pluralAttribute(final PluralAttribute.CollectionType collectionType) {

        final PluralAttribute<?, ?, ?> attr = Mockito.mock(PluralAttribute.class);
        given(attr.isCollection()).willReturn(true);
        doReturn(collectionType).when(attr).getCollectionType();
        return attr;
    }

    /** Stand-in entity type — only the class literal matters; no real fields are touched. */
    private static final class SampleEntity {
        // Stand-in entity for resolver tests
    }
}
