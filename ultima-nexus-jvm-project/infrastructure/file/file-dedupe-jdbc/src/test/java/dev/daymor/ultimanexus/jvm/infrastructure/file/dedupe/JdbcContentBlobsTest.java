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

package dev.daymor.ultimanexus.jvm.infrastructure.file.dedupe;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link JdbcContentBlobs}: the statements it runs and how it reads their outcome.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class JdbcContentBlobsTest {

    /** The ledger table the probes address. */
    private static final String TABLE = "track_audio_file_blob";

    /** The checksum the probes use. */
    private static final String CHECKSUM = "abc123";

    /** The key the probes use. */
    private static final String KEY = "k-song.mp3";

    /** The parameter name binding the checksum. */
    private static final String CHECKSUM_PARAMETER = "checksum";

    /** The statement reading a blob's storage key. */
    private static final String SELECT_KEY
        = "SELECT storage_key FROM track_audio_file_blob WHERE content_hash = :checksum";

    /** The parameters binding only the checksum. */
    private static final Map<String, Object> BY_CHECKSUM = Map.of(CHECKSUM_PARAMETER, CHECKSUM);

    /** The tenant the tenant-owned ledgers are probed as. */
    private static final String ACME = "acme";

    /** The parameter name binding the storage key. */
    private static final String STORAGE_KEY_PARAMETER = "storageKey";

    /** The statement adding a reference to a blob. */
    private static final String ACQUIRE
        = "UPDATE track_audio_file_blob SET refs = refs + 1 WHERE content_hash = :checksum";

    /** The parameter name binding the tenant. */
    private static final String TENANT = "tenant";

    /** The mocked operations. */
    @Mock
    private NamedParameterJdbcOperations jdbc;

    @Test
    void shouldCreateTheBlobWithOneReferenceUnlessOneExists() {

        final String sql = "INSERT INTO track_audio_file_blob (content_hash, storage_key, refs) "
            + "VALUES (:checksum, :storageKey, 1) ON CONFLICT (content_hash) DO NOTHING";
        given(jdbc.update(sql, Map.of(CHECKSUM_PARAMETER, CHECKSUM, STORAGE_KEY_PARAMETER, KEY))).willReturn(1);

        assertThat(blobs().create(CHECKSUM, KEY)).isTrue();
    }

    @Test
    void shouldReportTheBlobNotCreatedWhenOneAlreadyExists() {

        given(jdbc.update(startsWith("INSERT INTO "), ArgumentMatchers.<Map<String, ?>>any())).willReturn(0);

        assertThat(blobs().create(CHECKSUM, KEY)).isFalse();
    }

    @Test
    void shouldAddOneReferenceAndReportWhetherTheBlobExisted() {

        given(jdbc.update(ACQUIRE, BY_CHECKSUM)).willReturn(1);

        assertThat(blobs().acquire(CHECKSUM)).isTrue();
    }

    @Test
    void shouldReadTheStorageKeyOfTheBlob() {

        given(jdbc.queryForList(SELECT_KEY, BY_CHECKSUM, String.class)).willReturn(List.of(KEY));

        assertThat(blobs().storageKeyOf(CHECKSUM)).contains(KEY);
    }

    @Test
    void shouldReadNoStorageKeyWhenThereIsNoBlob() {

        given(jdbc.queryForList(SELECT_KEY, BY_CHECKSUM, String.class)).willReturn(List.of());

        assertThat(blobs().storageKeyOf(CHECKSUM)).isEmpty();
    }

    @Test
    void shouldRemoveOneReference() {

        blobs().decrement(CHECKSUM);

        then(jdbc).should()
            .update("UPDATE track_audio_file_blob SET refs = refs - 1 WHERE content_hash = :checksum", BY_CHECKSUM);
    }

    @Test
    void shouldDropTheBlobOnlyWhileNothingReferencesIt() {

        given(
            jdbc.update("DELETE FROM track_audio_file_blob WHERE content_hash = :checksum AND refs <= 0", BY_CHECKSUM))
            .willReturn(1);

        assertThat(blobs().dropIfUnreferenced(CHECKSUM)).isTrue();
    }

    @Test
    void shouldRefuseTableNameThatIsNotPlainIdentifier() {

        assertThatThrownBy(() -> new JdbcContentBlobs(jdbc, "blob; DROP TABLE x"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("plain SQL identifier");
    }

    @Test
    void shouldStateTheTenantInEveryStatementOfTheRowLevelLedger() {

        final Map<String, Object> mine = Map.of(CHECKSUM_PARAMETER, CHECKSUM, TENANT, ACME);
        final JdbcContentBlobs ledger = JdbcContentBlobs.rowLevel(jdbc, TABLE, () -> ACME);
        given(jdbc.update(
            "INSERT INTO track_audio_file_blob (tenant_id, content_hash, storage_key, refs) "
                + "VALUES (:tenant, :checksum, :storageKey, 1) ON CONFLICT (tenant_id, content_hash) DO NOTHING",
            Map.of(CHECKSUM_PARAMETER, CHECKSUM, TENANT, ACME, STORAGE_KEY_PARAMETER, KEY))).willReturn(1);
        given(jdbc.update(
            "UPDATE track_audio_file_blob SET refs = refs + 1 WHERE tenant_id = :tenant AND content_hash = :checksum",
            mine)).willReturn(1);
        given(jdbc.queryForList(
            "SELECT storage_key FROM track_audio_file_blob WHERE tenant_id = :tenant AND content_hash = :checksum",
            mine, String.class)).willReturn(List.of(KEY));

        assertThat(ledger.create(CHECKSUM, KEY)).isTrue();
        assertThat(ledger.acquire(CHECKSUM)).isTrue();
        assertThat(ledger.storageKeyOf(CHECKSUM)).contains(KEY);
        ledger.decrement(CHECKSUM);
        ledger.dropIfUnreferenced(CHECKSUM);

        then(jdbc).should()
            .update("UPDATE track_audio_file_blob SET refs = refs - 1 WHERE tenant_id = :tenant "
                + "AND content_hash = :checksum", mine);
        then(jdbc).should()
            .update("DELETE FROM track_audio_file_blob WHERE tenant_id = :tenant AND content_hash = :checksum "
                + "AND refs <= 0", mine);
    }

    @Test
    void shouldRunNoStatementWhenTheRowLevelLedgerHasNoTenant() {

        final JdbcContentBlobs ledger = JdbcContentBlobs.rowLevel(jdbc, TABLE, JdbcContentBlobsTest::noTenant);

        assertThatThrownBy(() -> ledger.create(CHECKSUM, KEY)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ledger.acquire(CHECKSUM)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ledger.storageKeyOf(CHECKSUM)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ledger.decrement(CHECKSUM)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ledger.dropIfUnreferenced(CHECKSUM)).isInstanceOf(IllegalStateException.class);
        then(jdbc).shouldHaveNoInteractions();
    }

    @Test
    void shouldAskForTheTenantButStateNoneOnTheTableOfTheSchema() {

        final AtomicInteger asked = new AtomicInteger();
        final JdbcContentBlobs ledger = JdbcContentBlobs.schemaPerTenant(jdbc, TABLE, () -> {

            asked.incrementAndGet();
            return ACME;
        });
        given(jdbc.update(ACQUIRE, BY_CHECKSUM)).willReturn(1);

        assertThat(ledger.acquire(CHECKSUM)).isTrue();
        assertThat(asked).hasValue(1);
    }

    @Test
    void shouldRunNoStatementWhenTheSchemaLedgerHasNoTenant() {

        final JdbcContentBlobs ledger = JdbcContentBlobs.schemaPerTenant(jdbc, TABLE, JdbcContentBlobsTest::noTenant);

        assertThatThrownBy(() -> ledger.acquire(CHECKSUM)).isInstanceOf(IllegalStateException.class);
        then(jdbc).shouldHaveNoInteractions();
    }

    private static String noTenant() {

        throw new IllegalStateException("no tenant is bound");
    }

    private JdbcContentBlobs blobs() {

        return new JdbcContentBlobs(jdbc, TABLE);
    }
}
