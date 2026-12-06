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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TenantRoutePrecondition#checkAttachments}: the attachment routes of a tenant-scoped entity
 * read the row through its tenant-confined by-id read, so the entity must offer that read; the schema strategy and a
 * deduplicated attachment are accepted, because every object is keyed under its tenant and the ledger is the tenant's.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantRoutePreconditionTest {

    /** The declaration under test. */
    private static final String ACCOUNT_FQN = "com.example.Account";

    /** The attachment annotation. */
    private static final String STORE_FILE_FQN = "dev.daymor.ultimanexus.jvm.annotation.StoreFile";

    /** The attachment's name. */
    private static final String SCAN = "scan";

    /** The attachment's name member. */
    private static final String NAME = "name";

    /** The attachment's deduplication member. */
    private static final String DEDUPE = "dedupe";

    /** Deduplication by content. */
    private static final String CHECKSUM = "CHECKSUM";

    /** The create operation, offered without the by-id read. */
    private static final String SAVE = "SAVE";

    /** What the refusal of a missing by-id read names. */
    private static final String BY_ID_REMEDY = "FIND_BY_ID";

    /** Every attachment refusal opens with it. */
    private static final String REFUSAL = "@StoreFile on a @TenantScoped entity";

    @Test
    void shouldAcceptAttachmentOfRowLevelTenantScopedEntityOnEveryStore() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<Boolean> accepted = List.of(OutputAdapterKind.JPA, OutputAdapterKind.JDBC, OutputAdapterKind.JOOQ)
            .stream()
            .map(store -> TenantRoutePrecondition.checkAttachments(
                SoftDeleteAdapterFixtures.tenantScoped(store, false, false), withAttachment(), environment))
            .toList();

        assertThat(accepted).containsOnly(true);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptAttachmentOfOwnedTenantScopedEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = TenantRoutePrecondition.checkAttachments(
            SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JDBC, false, true), withAttachment(), environment);

        assertThat(accepted).isTrue();
    }

    @Test
    void shouldRefuseAttachmentWhenTenantScopedEntityHasNoByIdRead() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted
            = TenantRoutePrecondition.checkAttachments(SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JPA,
                TenantStrategyKind.ROW_LEVEL, CrudOperationSet.of(SAVE, "FIND_ALL")), withAttachment(), environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(REFUSAL).contains(BY_ID_REMEDY);
    }

    @Test
    void shouldAcceptAttachmentUnderSchemaStrategyOnEveryStore() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final List<
            Boolean> accepted
                = List
                    .of(OutputAdapterKind.JPA, OutputAdapterKind.JDBC, OutputAdapterKind.JOOQ, OutputAdapterKind.R2DBC)
                    .stream()
                    .map(store -> TenantRoutePrecondition.checkAttachments(SoftDeleteAdapterFixtures.tenantScoped(store,
                        TenantStrategyKind.SCHEMA, CrudOperationSet.all()), withAttachment(), environment))
                    .toList();

        assertThat(accepted).containsOnly(true);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptDeduplicatedAttachmentOfTenantScopedEntityUnderBothStrategies() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final FakeSourceType deduplicated = withAttachment()
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, "copy").with(DEDUPE, CHECKSUM));

        final List<
            Boolean> accepted
                = List.of(TenantStrategyKind.ROW_LEVEL, TenantStrategyKind.SCHEMA)
                    .stream()
                    .map(strategy -> TenantRoutePrecondition.checkAttachments(SoftDeleteAdapterFixtures.tenantScoped(
                        OutputAdapterKind.JOOQ, strategy, CrudOperationSet.all()), deduplicated, environment))
                    .toList();

        assertThat(accepted).containsOnly(true);
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldReportTheMissingByIdReadWhateverElseTheAttachmentsDeclare() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = TenantRoutePrecondition.checkAttachments(
            SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JPA, TenantStrategyKind.SCHEMA,
                CrudOperationSet.of(SAVE)),
            FakeSourceType.of(ACCOUNT_FQN, SourceShape.RECORD, List.of("id"), List.of())
                .withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, SCAN).with(DEDUPE, CHECKSUM)),
            environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(BY_ID_REMEDY);
    }

    @Test
    void shouldAcceptAttachmentWhenEntityIsNotTenantScoped() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = TenantRoutePrecondition.checkAttachments(
            SoftDeleteAdapterFixtures.hardDeleting(OutputAdapterKind.JDBC), withAttachment(), environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptTenantScopedEntityWithoutAttachment() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = TenantRoutePrecondition.checkAttachments(
            SoftDeleteAdapterFixtures.tenantScoped(OutputAdapterKind.JOOQ, TenantStrategyKind.SCHEMA,
                CrudOperationSet.of(SAVE)),
            FakeSourceType.of(ACCOUNT_FQN, SourceShape.RECORD, List.of("id"), List.of()), environment);

        assertThat(accepted).isTrue();
    }

    private static FakeSourceType withAttachment() {

        return FakeSourceType.of(ACCOUNT_FQN, SourceShape.RECORD, List.of("id"), List.of())
            .withAnnotation(FakeSourceAnnotation.of(STORE_FILE_FQN).with(NAME, SCAN));
    }
}
