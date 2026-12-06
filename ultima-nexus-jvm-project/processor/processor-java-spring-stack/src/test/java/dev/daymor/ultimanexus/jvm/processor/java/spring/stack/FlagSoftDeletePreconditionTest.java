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

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FlagSoftDeletePrecondition}, which refuses the soft-delete declaration the blocking JDBC and
 * jOOQ adapters cannot honour and stays inert everywhere else.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlagSoftDeletePreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Fragment of the message the ownership rejection carries. */
    private static final String OWNED_MESSAGE = "that is also @OwnedBy";

    @Test
    void shouldAcceptSoftDeleteOnJdbcEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported = FlagSoftDeletePrecondition
            .check(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JDBC, true), subject(), environment);

        assertThat(supported).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptSoftDeleteOnJooqEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported = FlagSoftDeletePrecondition
            .check(SoftDeleteAdapterFixtures.softDeleting(OutputAdapterKind.JOOQ, true), subject(), environment);

        assertThat(supported).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectSoftDeleteOnOwnedJdbcEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported = FlagSoftDeletePrecondition
            .check(SoftDeleteAdapterFixtures.softDeletingOwned(OutputAdapterKind.JDBC), subject(), environment);

        assertThat(supported).as("restoring or listing would bypass the owner narrowing").isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(OWNED_MESSAGE)
            .contains("@PersistJdbc");
    }

    @Test
    void shouldRejectSoftDeleteOnOwnedJooqEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported = FlagSoftDeletePrecondition
            .check(SoftDeleteAdapterFixtures.softDeletingOwned(OutputAdapterKind.JOOQ), subject(), environment);

        assertThat(supported).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(OWNED_MESSAGE)
            .contains("@PersistJooq");
    }

    @Test
    void shouldStayInertWhenTheEntityIsStoredOverJpa() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported = FlagSoftDeletePrecondition
            .check(SoftDeleteAdapterFixtures.softDeletingOwned(OutputAdapterKind.JPA), subject(), environment);

        assertThat(supported).as("the JPA stack filters and restores by owner").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldStayInertWhenTheEntityDoesNotSoftDelete() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean supported = FlagSoftDeletePrecondition
            .check(SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JDBC), subject(), environment);

        assertThat(supported).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static FakeSourceType subject() {

        return FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
    }
}
