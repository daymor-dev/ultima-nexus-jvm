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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link OwnedTargetRows}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class OwnedTargetRowsTest {

    /** The identifier a write names. */
    private static final String TARGET_ID = "playlist-1";

    /** The caller every scope is built for. */
    private static final String ALICE = "alice";

    /** The owner property of the referenced entity. */
    private static final String OWNER = "owner";

    /** The referenced entity's declaration. */
    private static final OwnershipPolicy POLICY = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "");

    /** The entity manager. */
    @Mock
    private EntityManager entityManager;

    /** The criteria builder. */
    @Mock
    private CriteriaBuilder builder;

    /** The count query. */
    @Mock
    private CriteriaQuery<Long> query;

    /** The referenced entity's query root. */
    @Mock
    private Root<Object> root;

    /** The executable count query. */
    @Mock
    private TypedQuery<Long> typed;

    /** A path stand-in. */
    @Mock
    private Path<Object> path;

    /** A predicate stand-in. */
    @Mock
    private Predicate predicate;

    private void stubTheCountQuery() {

        given(entityManager.getCriteriaBuilder()).willReturn(builder);
        given(builder.createQuery(Long.class)).willReturn(query);
        given(query.from(Object.class)).willReturn(root);
        given(query.select(any())).willReturn(query);
        given(entityManager.createQuery(query)).willReturn(typed);
    }

    @Test
    void shouldBeReadableWhenTheRowIsCountedInsideTheCallersScope() {

        stubTheCountQuery();
        stubIdAndOwnerPredicates();
        given(typed.getSingleResult()).willReturn(1L);

        final boolean readable
            = OwnedTargetRows.readable(entityManager, Object.class, TARGET_ID, OwnershipScope.ownedOnly(ALICE), POLICY);

        assertThat(readable).isTrue();
        then(builder).should().equal(path, ALICE);
    }

    @Test
    void shouldNotBeReadableWhenNoRowIsCounted() {

        stubTheCountQuery();
        stubIdAndOwnerPredicates();
        given(typed.getSingleResult()).willReturn(0L);

        final boolean readable
            = OwnedTargetRows.readable(entityManager, Object.class, TARGET_ID, OwnershipScope.ownedOnly(ALICE), POLICY);

        assertThat(readable).isFalse();
    }

    @Test
    void shouldMatchNothingWhenTheScopeIsClosed() {

        stubTheCountQuery();
        given(root.get("id")).willReturn(path);
        given(builder.equal(path, TARGET_ID)).willReturn(predicate);
        given(builder.disjunction()).willReturn(predicate);
        given(typed.getSingleResult()).willReturn(0L);

        final boolean readable
            = OwnedTargetRows.readable(entityManager, Object.class, TARGET_ID, OwnershipScope.closed(), POLICY);

        assertThat(readable).isFalse();
        then(builder).should().disjunction();
    }

    @Test
    void shouldRejectMissingIdentifier() {

        assertThatNullPointerException()
            .isThrownBy(
                () -> OwnedTargetRows.readable(entityManager, Object.class, null, OwnershipScope.closed(), POLICY))
            .withMessageContaining("id");
    }

    private void stubIdAndOwnerPredicates() {

        given(root.get("id")).willReturn(path);
        given(root.get(OWNER)).willReturn(path);
        given(builder.equal(any(Expression.class), any(Object.class))).willReturn(predicate);
        given(builder.or(any(Predicate[].class))).willReturn(predicate);
    }
}
