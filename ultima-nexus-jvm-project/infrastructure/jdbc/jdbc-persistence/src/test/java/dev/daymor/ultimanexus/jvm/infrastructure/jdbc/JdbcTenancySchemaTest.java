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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.JdbcConverter;
import org.springframework.jdbc.core.JdbcOperations;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Unit tests of {@link JdbcTenancy#schema(TenantContext)}: the schema strategy states no tenant predicate, and still
 * fails closed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcTenancySchemaTest {

    /** The statement the tests run. */
    private static final String SQL = "select 1";

    /** The tenant the tests bind. */
    private static final String TENANT = "acme";

    /** The count the template answers. */
    private static final long COUNT = 3L;

    /** The tenant context of the current unit of work. */
    private final TenantContext tenant = new ThreadLocalTenant();

    @Test
    void shouldRefuseStatementWithoutTenantBeforeItReachesTemplate() {

        final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
        final JdbcAggregateOperations confined = JdbcTenancy.schema(tenant).confine(template);

        assertThatThrownBy(() -> confined.count(Object.class)).isInstanceOf(TenantRequiredException.class);
        assertThatThrownBy(() -> confined.findById(1, Object.class)).isInstanceOf(TenantRequiredException.class);
        verifyNoInteractions(template);
    }

    @Test
    void shouldRunStatementWithTenantUnchangedAndWithNoPredicate() {

        final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
        given(template.count(Object.class)).willReturn(COUNT);
        tenant.set(TENANT);

        assertThat(JdbcTenancy.schema(tenant).confine(template).count(Object.class)).isEqualTo(COUNT);
        then(template).should().count(Object.class);
    }

    @Test
    void shouldReadMappingMetadataWithoutTenantBecauseAdapterReadsItWhenBuilt() {

        final JdbcAggregateOperations template = mock(JdbcAggregateOperations.class);
        final JdbcConverter converter = mock(JdbcConverter.class);
        given(template.getConverter()).willReturn(converter);

        assertThat(JdbcTenancy.schema(tenant).confine(template).getConverter()).isSameAs(converter);
    }

    @Test
    void shouldRefuseNamedParameterStatementWithoutTenantToo() {

        final NamedParameterJdbcOperations sql = mock(NamedParameterJdbcOperations.class);
        final NamedParameterJdbcOperations confined = JdbcTenancy.schema(tenant).confine(sql);

        assertThatThrownBy(() -> confined.queryForList(SQL, Map.of(), Integer.class))
            .isInstanceOf(TenantRequiredException.class);
        verifyNoInteractions(sql);
    }

    @Test
    void shouldGuardRawJdbcOperationsOfGuardedTemplateToo() {

        final NamedParameterJdbcOperations sql = mock(NamedParameterJdbcOperations.class);
        final JdbcOperations raw = mock(JdbcOperations.class);
        given(sql.getJdbcOperations()).willReturn(raw);
        tenant.set(TENANT);
        final JdbcOperations guarded = JdbcTenancy.schema(tenant).confine(sql).getJdbcOperations();
        tenant.clear();

        assertThatThrownBy(() -> guarded.queryForList(SQL)).isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldLeaveSqlOperationsAloneUnderRowLevelTenancy() {

        final NamedParameterJdbcOperations sql = mock(NamedParameterJdbcOperations.class);

        assertThat(JdbcTenancy.of(tenant).confine(sql)).isSameAs(sql);
        assertThat(JdbcTenancy.none().confine(sql)).isSameAs(sql);
    }
}
