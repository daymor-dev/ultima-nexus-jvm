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

package dev.daymor.ultimanexus.jvm.application.contract.history;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link HistoryQuery}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HistoryQueryTest {

    /** The audited entity type the queries are scoped to. */
    private static final String ENTITY_TYPE = "Order";

    /** The audited entity the queries are scoped to. */
    private static final AuditedRef REF = AuditedRef.of(ENTITY_TYPE, "019f8d62-74b2-7941-8ace-2fa3ae1b7cfa", "acme");

    /** The single revision the narrowing query reads. */
    private static final long REVISION = 3L;

    @Test
    void shouldScopeToWholeTrailWhenNoRevisionIsNamed() {

        // Act
        final HistoryQuery query = HistoryQuery.of(REF);

        // Assert
        assertThat(query.ref()).isEqualTo(REF);
        assertThat(query.entityType()).isEqualTo(REF.entityType());
        assertThat(query.entityId()).isEqualTo(REF.entityId());
        assertThat(query.tenant()).isEqualTo(REF.tenant());
        assertThat(query.revision()).isNull();
    }

    @Test
    void shouldScopeToOneRevisionWhenRevisionIsNamed() {

        // Act
        final HistoryQuery query = HistoryQuery.ofRevision(REF, REVISION);

        // Assert
        assertThat(query.revision()).isEqualTo(REVISION);
    }

    @Test
    void shouldCarryNoTenantWhenDeploymentIsSingleTenant() {

        // Act
        final HistoryQuery query = HistoryQuery.of(AuditedRef.of(ENTITY_TYPE, REF.entityId()));

        // Assert
        assertThat(query.tenant()).isNull();
    }

    @Test
    void shouldRejectCreationWhenReferenceIsNull() {

        // Act + Assert
        assertThatNullPointerException().isThrownBy(() -> HistoryQuery.of(null));
    }
}
