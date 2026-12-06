/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.processor.java.spring.schedule;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PatchInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.schedule.ScheduleDirective;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ScheduleRegistrarGenerator} on a {@code @TenantScoped} entity: a schedule fires with no tenant,
 * so the registrar hands the scheduler a task that runs the use case once per tenant, and an entity that is not
 * tenant-scoped keeps its single tenantless run.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantScheduleRegistrarGeneratorTest {

    /** Sample package the entity lives in. */
    private static final String PACKAGE = "com.example.invitation";

    /** The sample entity simple name. */
    private static final String ENTITY = "Invitation";

    /** The scheduled bulk method name. */
    private static final String EXPIRE = "expire";

    /** The declared logical schedule name. */
    private static final String SCHEDULE = "invitation-expiry";

    /** The cadence value meaning "unset". */
    private static final long UNSET = -1;

    /** Canonical processor name. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The per-tenant runner type the registrar resolves. */
    private static final String RUNNER = "TenantScheduledTasks";

    /** The reactive per-tenant runner type the registrar resolves. */
    private static final String REACTIVE_RUNNER = "ReactiveTenantScheduledTasks";

    /** The provider type of the runner field. */
    private static final String PROVIDER = "ObjectProvider<";

    /** The end of the runner field's declaration. */
    private static final String RUNNER_FIELD = "> tenantScheduledTasks";

    /** The start of the runner resolution. */
    private static final String RESOLVE = "tenantScheduledTasks.getIfAvailable(";

    /** The end of the runner resolution, the refusing fallback. */
    private static final String FALLBACK = "::unavailable)";

    /** The start of the per-tenant registration. */
    private static final String PER_TENANT = "tenantScheduledTasks.perTenant(\"";

    /** The end of the per-tenant registration, the task of the use case. */
    private static final String TASK
        = "\", () -> invitationExpireUseCase.invoke(new InvitationExpireCommand(" + "FilterRequest.empty())))";

    /** The id type of the entity. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** A row-level tenant scope. */
    private static final PersistenceFlags TENANT_SCOPED = new PersistenceFlags(false, false, false,
        TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), OwnershipConfig.none());

    @Test
    void shouldRunTheUseCaseOncePerTenantWhenTheEntityIsTenantScoped() {

        // Arrange
        final EntityMetadata metadata = metadata(TENANT_SCOPED);

        // Act
        final String code = generator(metadata, false).generate().toString();

        // Assert
        assertThat(code).as("resolves the per-tenant runner, refusing with a clear message without tenancy")
            .contains(PROVIDER + RUNNER + RUNNER_FIELD)
            .contains(RESOLVE + RUNNER + FALLBACK);
        assertThat(code).as("hands the scheduler the per-tenant task under the schedule's name")
            .contains("scheduledTaskPort.register(ScheduleDefinition.cron(\"" + SCHEDULE + "\"")
            .contains(PER_TENANT + SCHEDULE + TASK);
    }

    @Test
    void shouldRunTheUseCaseOnceWithNoTenantWhenTheEntityIsNotTenantScoped() {

        // Arrange
        final EntityMetadata metadata = metadata(PersistenceFlags.NONE);

        // Act
        final String code = generator(metadata, false).generate().toString();

        // Assert
        assertThat(code).doesNotContain(RUNNER)
            .doesNotContain("perTenant")
            .contains("() -> invitationExpireUseCase.invoke(new InvitationExpireCommand(FilterRequest.empty()))");
    }

    @Test
    void shouldRunThePublisherOncePerTenantWhenTheReactiveEntityIsTenantScoped() {

        // Arrange
        final EntityMetadata metadata = metadata(TENANT_SCOPED);

        // Act
        final String code = generator(metadata, true).generate().toString();

        // Assert
        assertThat(code).as("resolves the reactive per-tenant runner, refusing clearly without the reactive tenancy")
            .contains(PROVIDER + REACTIVE_RUNNER + RUNNER_FIELD)
            .contains(RESOLVE + REACTIVE_RUNNER + FALLBACK)
            .doesNotContain(" " + RUNNER + " ");
        assertThat(code).as("hands the scheduler the per-tenant publisher supplier under the schedule's name")
            .contains("scheduledTaskPort.registerReactive(ScheduleDefinition.cron(\"" + SCHEDULE + "\"")
            .contains(PER_TENANT + SCHEDULE + TASK);
    }

    private static ScheduleRegistrarGenerator generator(final EntityMetadata metadata, final boolean reactive) {

        final ActionDescriptor expire = ActionDescriptor.of(EXPIRE, ActionShape.BULK_MUTATION, List.of(),
            ClassName.get(PACKAGE, ENTITY), new ActionEndpoint(EXPIRE, "POST", "", List.of(), false, "", "AUTO"));

        return new ScheduleRegistrarGenerator(metadata,
            List.of(new ScheduledAction(expire,
                new ScheduleDirective(EXPIRE, SCHEDULE, "0 0 2 * * *", UNSET, UNSET, 0, "UTC"))),
            new ActionNaming(metadata), PROCESSOR_NAME, reactive);
    }

    private static EntityMetadata metadata(final PersistenceFlags flags) {

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), "invitations", PatchInfo.defaults(), ApiMetaConfig.disabled())
            .persistence("invitation", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .build();
    }
}
