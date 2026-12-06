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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntitySnapshot}: which stored coordinate each accessor carries, and the names of the write
 * variants that report them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntitySnapshotTest {

    /** The plain write's name. */
    private static final String SAVE = "save";

    /** The variable holding the stored entity. */
    private static final String ENTITY = "entity";

    @Test
    void shouldReadVersionAndLastModifiedFromTheStoredEntityWhenVersionedAndAuditable() {

        assertThat(EntitySnapshot.arguments(SoftDeleteAdapterFixtures.versionedAuditableMapped(OutputAdapterKind.JDBC),
            ENTITY)).isEqualTo("entity.getVersion(), entity.getLastModifiedAt()");
    }

    @Test
    void shouldReadOnlyTheVersionWhenVersionedAlone() {

        assertThat(EntitySnapshot.arguments(SoftDeleteAdapterFixtures.versioned(OutputAdapterKind.JDBC), ENTITY))
            .isEqualTo("entity.getVersion(), null");
    }

    @Test
    void shouldReadOnlyTheLastModifiedWhenAuditableAlone() {

        assertThat(EntitySnapshot.arguments(SoftDeleteAdapterFixtures.auditable(OutputAdapterKind.JOOQ), "saved"))
            .isEqualTo("null, saved.getLastModifiedAt()");
    }

    @Test
    void shouldReadNothingWhenNeitherVersionedNorAuditable() {

        assertThat(EntitySnapshot.captured(SoftDeleteAdapterFixtures.plainMapped(OutputAdapterKind.JDBC))).isFalse();
        assertThat(EntitySnapshot.arguments(SoftDeleteAdapterFixtures.plainMapped(OutputAdapterKind.JDBC), ENTITY))
            .isEqualTo("null, null");
    }

    @Test
    void shouldCaptureWhenEitherCoordinateIsHeld() {

        assertThat(EntitySnapshot.captured(SoftDeleteAdapterFixtures.versioned(OutputAdapterKind.JDBC))).isTrue();
        assertThat(EntitySnapshot.captured(SoftDeleteAdapterFixtures.auditable(OutputAdapterKind.JDBC))).isTrue();
    }

    @Test
    void shouldSuffixTheReportingVariantOfWrite() {

        assertThat(EntitySnapshot.versionedName(SAVE, true)).isEqualTo("saveVersioned");
        assertThat(EntitySnapshot.versionedName(SAVE, false)).isEqualTo(SAVE);
    }
}
