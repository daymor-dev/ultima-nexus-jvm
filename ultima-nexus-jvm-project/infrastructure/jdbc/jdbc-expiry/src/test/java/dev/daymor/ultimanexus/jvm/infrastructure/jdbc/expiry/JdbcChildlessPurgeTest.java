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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc.expiry;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ChildlessTarget;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryColumn;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryStatements;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.PurgeStep;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the purge of parents that lost their last child, against an in-memory database: a parent with a
 * child, a parent younger than the grace and a parent that gained a child between the two statements all survive.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcChildlessPurgeTest {

    /** The moment every run believes it is. */
    private static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");

    /** The clock the purger reads. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The grace a parent must outlive before it can be taken. */
    private static final Duration GRACE = Duration.ofHours(1);

    /** A parent old enough to be taken. */
    private static final Instant OLD = NOW.minus(GRACE).minusSeconds(1);

    /** A parent still inside the grace. */
    private static final Instant YOUNG = NOW.minus(GRACE).plusSeconds(1);

    /** The batch size of the runs. */
    private static final int BATCH = 2;

    /** More batches than the fixtures need. */
    private static final int MANY_BATCHES = 50;

    /** The bind name of a key. */
    private static final String ID = "id";

    /** The parent table and the bind name of a parent. */
    private static final String SESSION = "session";

    /** The first child table. */
    private static final String TOKEN = "token";

    /** The second child table. */
    private static final String DEVICE = "device";

    /** The child column pointing at the parent. */
    private static final String SESSION_ID = "session_id";

    /** The parents the bounded run starts with. */
    private static final int ORPHANS = 5;

    /** The client over the in-memory database. */
    private JdbcClient client;

    /** The purge under test. */
    private JdbcExpiryPurger purger;

    /** The target under test. */
    private ChildlessTarget target;

    @BeforeEach
    void setUp() {

        client = JdbcClient
            .create(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        client.sql("CREATE TABLE session (id UUID PRIMARY KEY, created_at TIMESTAMP WITH TIME ZONE NOT NULL)").update();
        client.sql("CREATE TABLE token (id UUID PRIMARY KEY, session_id UUID NOT NULL)").update();
        client.sql("CREATE TABLE device (id UUID PRIMARY KEY, session_id UUID NOT NULL)").update();
        target = new ChildlessTarget("session-childless", SESSION, ID, "created_at", ExpiryColumn.INSTANT,
            List.of(new ChildlessTarget.Child(TOKEN, SESSION_ID), new ChildlessTarget.Child(DEVICE, SESSION_ID)));
        purger = new JdbcExpiryPurger(client, CLOCK, target);
    }

    private UUID parent(final Instant createdAt) {

        final UUID id = UUID.randomUUID();

        client.sql("INSERT INTO session (id, created_at) VALUES (:id, :at)")
            .param(ID, id)
            .param("at", OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
            .update();
        return id;
    }

    private void child(final String table, final UUID parent) {

        client.sql("INSERT INTO " + table + " (id, session_id) VALUES (:id, :session)")
            .param(ID, UUID.randomUUID())
            .param(SESSION, parent)
            .update();
    }

    private boolean exists(final UUID id) {

        return client.sql("SELECT COUNT(*) FROM session WHERE id = :id").param(ID, id).query(Long.class).single() == 1;
    }

    @Test
    void shouldDeleteAnOldParentWithoutChildren() {

        final UUID orphan = parent(OLD);

        final ExpiryResult result = purger.purge(new ExpiryPolicy(GRACE, BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isEqualTo(1);
        assertThat(exists(orphan)).isFalse();
    }

    @Test
    void shouldKeepParentsWithChildrenInAnyTable() {

        final UUID withToken = parent(OLD);
        final UUID withDevice = parent(OLD);
        child(TOKEN, withToken);
        child(DEVICE, withDevice);

        final ExpiryResult result = purger.purge(new ExpiryPolicy(GRACE, BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isZero();
        assertThat(exists(withToken)).isTrue();
        assertThat(exists(withDevice)).isTrue();
    }

    @Test
    void shouldKeepParentsYoungerThanTheGraceSoTheirFirstChildCanArrive() {

        final UUID fresh = parent(YOUNG);

        final ExpiryResult result = purger.purge(new ExpiryPolicy(GRACE, BATCH, MANY_BATCHES));

        assertThat(result.deleted()).isZero();
        assertThat(exists(fresh)).isTrue();
    }

    @Test
    void shouldNotDeleteParentsThatGainedChildrenAfterSelection() {

        final UUID raced = parent(OLD);
        final PurgeStep step = target.steps().getFirst();
        final Object cutoff = step.cutoff(NOW, new ExpiryPolicy(GRACE, BATCH, MANY_BATCHES), ZoneId.systemDefault());
        final List<UUID> selected = client.sql(step.select())
            .param(ExpiryStatements.CUTOFF, cutoff)
            .param(ExpiryStatements.LIMIT, BATCH)
            .query(UUID.class)
            .list();

        child(TOKEN, raced);
        final int deleted = client.sql(step.delete())
            .param(ExpiryStatements.IDS, selected)
            .param(ExpiryStatements.CUTOFF, cutoff)
            .update();

        assertThat(selected).containsExactly(raced);
        assertThat(deleted).isZero();
        assertThat(exists(raced)).isTrue();
    }

    @Test
    void shouldDeleteTheParentOnceItsLastChildIsGone() {

        final UUID parent = parent(OLD);
        child(TOKEN, parent);
        purger.purge(new ExpiryPolicy(GRACE, BATCH, MANY_BATCHES));
        assertThat(exists(parent)).isTrue();

        client.sql("DELETE FROM token").update();
        purger.purge(new ExpiryPolicy(GRACE, BATCH, MANY_BATCHES));

        assertThat(exists(parent)).isFalse();
    }

    @Test
    void shouldBoundTheNumberOfParentsDeletedPerRun() {

        for (int i = 0; i < ORPHANS; i++) {

            parent(OLD);
        }

        final ExpiryResult result = purger.purge(new ExpiryPolicy(GRACE, BATCH, 2));

        assertThat(result.deleted()).isEqualTo(2L * BATCH);
        assertThat(result.truncated()).isTrue();
    }
}
