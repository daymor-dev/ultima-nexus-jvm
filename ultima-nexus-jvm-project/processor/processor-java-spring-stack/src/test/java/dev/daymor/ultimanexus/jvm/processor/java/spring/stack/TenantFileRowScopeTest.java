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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.file.RowScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the file routes of a {@code @TenantScoped} entity are scoped: they read the row through the entity's
 * own service, which confines it to the caller's tenant, and a write narrows to the owner-only scope only when the
 * entity is owned too.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantFileRowScopeTest {

    @Test
    void shouldScopeTheFilesOfTenantScopedEntityThroughItsService() {

        final RowScope rows = RowScope.of(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JDBC, false, false));

        assertThat(rows.scoped()).isTrue();
        assertThat(rows.scopedRows().service().simpleName()).isEqualTo("AccountService");
        assertThat(rows.scopedRows().owned()).isFalse();
    }

    @Test
    void shouldNarrowWritesToTheOwnerWhenTenantScopedEntityIsOwnedToo() {

        final RowScope rows = RowScope.of(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JOOQ, false, true));

        assertThat(rows.scopedRows().owned()).isTrue();
    }

    @Test
    void shouldLeaveTheFilesOfAnEntityWithNeitherOwnerNorTenantOpen() {

        assertThat(RowScope.of(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JPA)).scoped()).isFalse();
    }
}
