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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.jpa;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link JdbcSubjectKeyStore}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcSubjectKeyStoreTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier. */
    private static final String CUSTOMER_ID = "cust-1";

    /** The tenant a tenant-scoped subject belongs to. */
    private static final String TENANT = "acme";

    /** The value a single-tenant deployment stores in the tenant column. */
    private static final String NO_TENANT = "";

    /** The subject the requests are about. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, CUSTOMER_ID);

    /** Key material a stored key holds. */
    private static final byte[] STORED = "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);

    /** Key material a freshly generated key holds. */
    private static final byte[] GENERATED = "fedcba9876543210fedcba9876543210".getBytes(StandardCharsets.UTF_8);

    /** A fixed clock so the recorded instant is deterministic. */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-08-01T12:00:00Z"), ZoneOffset.UTC);

    /** The template the store runs statements through. */
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    /** The store under test. */
    private final JdbcSubjectKeyStore store
        = new JdbcSubjectKeyStore(jdbcTemplate, () -> SubjectKey.of(GENERATED), CLOCK);

    @Test
    void shouldReturnTheStoredKeyWhenTheSubjectAlreadyHasOne() {

        givenStoredMaterial(STORED);

        final SubjectKey key = store.getOrCreate(SUBJECT);

        assertThat(key.material()).isEqualTo(STORED);
        then(jdbcTemplate).should(never()).update(anyString(), any(), any(), any(), any(), any());
    }

    @Test
    void shouldFindNothingWhenTheKeyWasDestroyed() {

        givenNoStoredMaterial();

        final Optional<SubjectKey> found = store.find(SUBJECT);

        assertThat(found).isEmpty();
    }

    @Test
    void shouldReportDestroyedWhenKeyRowWasRemoved() {

        given(jdbcTemplate.update(anyString(), eq(CUSTOMER), eq(CUSTOMER_ID), eq(NO_TENANT))).willReturn(1);

        assertThat(store.destroy(SUBJECT)).isTrue();
    }

    @Test
    void shouldReportNothingDestroyedWhenTheSubjectHadNoKey() {

        given(jdbcTemplate.update(anyString(), eq(CUSTOMER), eq(CUSTOMER_ID), eq(NO_TENANT))).willReturn(0);

        assertThat(store.destroy(SUBJECT)).isFalse();
    }

    @Test
    void shouldScopeTheKeyToTheTenantWhenTheSubjectIsTenantScoped() {

        given(jdbcTemplate.update(anyString(), eq(CUSTOMER), eq(CUSTOMER_ID), eq(TENANT))).willReturn(1);

        assertThat(store.destroy(SubjectRef.of(CUSTOMER, CUSTOMER_ID, TENANT))).isTrue();
    }

    @Test
    void shouldReadBackTheWinningKeyWhenConcurrentWriterInsertedFirst() {

        // The insert is ignored on conflict, so the key every value gets encrypted under is whichever row won —
        // re-reading is what makes concurrent creation idempotent.
        doReturn(List.of()).doReturn(List.of(STORED))
            .when(jdbcTemplate)
            .query(anyString(), rowMapper(), eq(CUSTOMER), eq(CUSTOMER_ID), eq(NO_TENANT));

        final SubjectKey key = store.getOrCreate(SUBJECT);

        assertThat(key.material()).isEqualTo(STORED);
    }

    @Test
    void shouldUseTheGeneratedKeyWhenNoRowExistsAfterInsert() {

        givenNoStoredMaterial();

        final SubjectKey key = store.getOrCreate(SUBJECT);

        assertThat(key.material()).isEqualTo(GENERATED);
    }

    private static RowMapper<byte[]> rowMapper() {

        // A typed matcher rather than any(RowMapper.class): the raw class literal makes the query(...) call
        // unchecked, which the build treats as an error.
        return argThat(mapper -> true);
    }

    private void givenStoredMaterial(final byte[] material) {

        doReturn(List.of(material)).when(jdbcTemplate)
            .query(anyString(), rowMapper(), eq(CUSTOMER), eq(CUSTOMER_ID), eq(NO_TENANT));
    }

    private void givenNoStoredMaterial() {

        doReturn(List.of()).when(jdbcTemplate)
            .query(anyString(), rowMapper(), eq(CUSTOMER), eq(CUSTOMER_ID), eq(NO_TENANT));
    }
}
