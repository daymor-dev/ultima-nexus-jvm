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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.r2dbc.test.autoconfigure.DataR2dbcTest;
import org.springframework.data.annotation.Id;
import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.InsertOnlyProperty;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.AuditStamp;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test proving the audit stamping a generated reactive adapter performs, against a live Postgres.
 *
 * <p>
 * The cases replay the shape the adapter generates: the write is the continuation of the mark, so the author is read
 * from the Reactor context of the subscription that carries the write, the creation columns are insert-only so a
 * replacement that carries none cannot blank them, and a write by field name sets the last-modification columns with
 * the ones it names.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@DataR2dbcTest
class R2dbcAuditStampIT {

    /** The Reactor context key the test auditor reads the author from, standing in for the security context. */
    private static final String AUTHOR_KEY = "author";

    /** The label of a created row. */
    private static final String FIRST = "first";

    /** The label of a rewritten row. */
    private static final String SECOND = "second";

    /** The creator. */
    private static final String ALICE = "alice";

    /** The later writer. */
    private static final String BOB = "bob";

    /** The autowired reactive template the helper runs against. */
    @Autowired
    private R2dbcEntityTemplate template;

    /** Stamps a write with the author the subscription's context names. */
    private final ReactiveAuditStamp audit = new ReactiveAuditStamp(R2dbcAuditStampIT::contextAuditor);

    /** The conditional writer of the audited rows. */
    private R2dbcConditionalWriter<AuditedRow> writer;

    @BeforeEach
    void setUp() {

        template.getDatabaseClient()
            .sql("CREATE TABLE IF NOT EXISTS audited_row (id UUID PRIMARY KEY, label VARCHAR(64), "
                + "created_at TIMESTAMPTZ, last_modified_at TIMESTAMPTZ, created_by VARCHAR(64), "
                + "last_modified_by VARCHAR(64))")
            .then()
            .then(template.getDatabaseClient().sql("DELETE FROM audited_row").then())
            .block();
        writer = new R2dbcConditionalWriter<>(template, AuditedRow.class);
    }

    @Test
    void shouldRecordTheAuthorOfTheSubscriptionAndOneInstantWhenInserting() {

        final UUID id = UUID.randomUUID();

        create(id, FIRST, ALICE);

        final AuditedRow stored = stored(id);
        assertThat(stored.createdAt()).isNotNull();
        assertThat(stored.lastModifiedAt()).as("one mark stamps the creation and the modification")
            .isEqualTo(stored.createdAt());
        assertThat(stored.createdBy()).isEqualTo(ALICE);
        assertThat(stored.lastModifiedBy()).isEqualTo(ALICE);
    }

    @Test
    void shouldRecordNoAuthorWhenTheSubscriptionNamesNone() {

        final UUID id = UUID.randomUUID();

        audit.mark()
            .flatMap(mark -> template.insert(new AuditedRow(id, FIRST, mark.at(), mark.at(), mark.by(), mark.by())))
            .block();

        assertThat(stored(id).createdBy()).isNull();
        assertThat(stored(id).createdAt()).isNotNull();
    }

    @Test
    void shouldKeepTheCreationColumnsAndMoveTheModificationOnesWhenAnotherAuthorReplaces() {

        final UUID id = UUID.randomUUID();
        create(id, FIRST, ALICE);
        final AuditedRow created = stored(id);

        // The replacement a request builds carries no creation data, as the entity mapper ignores the audit columns.
        replace(id, SECOND, BOB);

        final AuditedRow replaced = stored(id);
        assertThat(replaced.label()).isEqualTo(SECOND);
        assertThat(replaced.createdAt()).as("the creation instant is written once").isEqualTo(created.createdAt());
        assertThat(replaced.createdBy()).isEqualTo(ALICE);
        assertThat(replaced.lastModifiedAt()).isAfter(created.lastModifiedAt());
        assertThat(replaced.lastModifiedBy()).isEqualTo(BOB);
    }

    @Test
    void shouldSetTheLastModificationColumnsWithTheOnesNamedWhenWritingByFieldName() {

        final UUID id = UUID.randomUUID();
        create(id, FIRST, ALICE);
        final AuditedRow created = stored(id);

        audit.mark()
            .flatMap(mark -> writer.updateFieldsIf(new AuditedRow(id, SECOND, null, mark.at(), null, mark.by()),
                AuditStamp.withModified(Set.of("label")), Criteria.empty()))
            .contextWrite(context -> context.put(AUTHOR_KEY, BOB))
            .block();

        final AuditedRow patched = stored(id);
        assertThat(patched.label()).isEqualTo(SECOND);
        assertThat(patched.createdAt()).isEqualTo(created.createdAt());
        assertThat(patched.createdBy()).isEqualTo(ALICE);
        assertThat(patched.lastModifiedAt()).isAfter(created.lastModifiedAt());
        assertThat(patched.lastModifiedBy()).isEqualTo(BOB);
    }

    @Test
    void shouldRefuseCreationColumnNamedWhenWritingByFieldName() {

        final UUID id = UUID.randomUUID();
        create(id, FIRST, ALICE);

        StepVerifier
            .create(writer.updateFieldsIf(new AuditedRow(id, SECOND, null, null, "mallory", null),
                AuditStamp.withModified(Set.of("createdBy")), Criteria.empty()))
            .verifyError(IllegalArgumentException.class);
    }

    private void create(final UUID id, final String label, final String author) {

        audit.mark()
            .flatMap(mark -> template.insert(new AuditedRow(id, label, mark.at(), mark.at(), mark.by(), mark.by())))
            .contextWrite(context -> context.put(AUTHOR_KEY, author))
            .block();
    }

    private void replace(final UUID id, final String label, final String author) {

        audit.mark()
            .flatMap(mark -> writer.updateWithin(new AuditedRow(id, label, null, mark.at(), null, mark.by()),
                Criteria.empty()))
            .contextWrite(context -> context.put(AUTHOR_KEY, author))
            .block();
    }

    private AuditedRow stored(final UUID id) {

        final AuditedRow row = template.selectOne(Query.query(Criteria.where("id").is(id)), AuditedRow.class).block();

        assertThat(row).as("the row is stored").isNotNull();

        return row;
    }

    private static ReactiveAuditorAware<String> contextAuditor() {

        return () -> Mono.deferContextual(context -> Mono.justOrEmpty(context.<String>getOrEmpty(AUTHOR_KEY)));
    }

    /**
     * A row of an audited table, as the generated entity of an auditable reactive entity maps it.
     *
     * @param id             the identifier.
     * @param label          a label.
     * @param createdAt      when the row was created, written on insert only.
     * @param lastModifiedAt when the row was last written.
     * @param createdBy      who created the row, written on insert only.
     * @param lastModifiedBy who last wrote the row.
     */
    @Table("audited_row")
    private record AuditedRow(
        @Id UUID id, @Column("label") String label,
        @InsertOnlyProperty @Column("created_at") @Nullable Instant createdAt,
        @Column("last_modified_at") @Nullable Instant lastModifiedAt,
        @InsertOnlyProperty @Column("created_by") @Nullable String createdBy,
        @Column("last_modified_by") @Nullable String lastModifiedBy) {}
}
