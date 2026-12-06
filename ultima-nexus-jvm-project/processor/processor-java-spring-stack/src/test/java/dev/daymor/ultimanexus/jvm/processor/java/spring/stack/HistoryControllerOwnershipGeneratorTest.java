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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated history controllers scope the trail of an {@code @OwnedBy} entity to the caller and
 * leave an unowned entity's controller as it was.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HistoryControllerOwnershipGeneratorTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The save operation. */
    private static final String SAVE_OP = "SAVE";

    /** The entity under test. */
    private static final String ENTITY = "Note";

    /** The generated service the controller reads through. */
    private static final String SERVICE = "NoteService";

    /** The hook's parameter list. */
    private static final String PARAMETER = "(final String id)";

    /** The hook the controller overrides. */
    private static final String HOOK = "requireTrailReadable";

    /** The signature start of a hook answering nothing. */
    private static final String VOID_HOOK = "public Mono<Void> ";

    /** The reactive step answering a missing row as not found. */
    private static final String MISSING_STEP = "switchIfEmpty(Mono.error(() -> new NotFoundException(";

    /** The processor name stamped on the controllers. */
    private static final String PROCESSOR = "proc.Name";

    /** The operation the trail is confined through. */
    private static final String FIND_BY_ID = "FIND_BY_ID";

    /** The blocking hook's signature. */
    private static final String HOOK_SIGNATURE = "public void requireTrailReadable(final String id)";

    /** The read through the entity's own service the hook runs. */
    private static final String READ_THROUGH_SERVICE = "service.findById(UUID.fromString(id));";

    /** The inheritance every fixture declares: none. */
    private static final InheritanceInfo INHERITANCE = new InheritanceInfo("NONE", "dtype", "");

    @Test
    void shouldReadTheRowThroughTheServiceBeforeServingTheTrailWhenOwned() {

        final String code
            = new HistoryControllerClassGenerator(note(true), HistoryStrategy.SNAPSHOT, PROCESSOR).generate()
                .toString();

        assertThat(code).contains("private final " + SERVICE + " service;")
            .contains("final " + SERVICE + " service")
            .contains(HOOK_SIGNATURE)
            .contains(READ_THROUGH_SERVICE);
    }

    @Test
    void shouldReadTheRowThroughTheServiceBeforeServingTheTrailWhenTenantScoped() {

        // The service's by-id read is confined to the caller's tenant on every store, so a trail of another
        // tenant's row answers 404 before any revision is read.
        final String code = new HistoryControllerClassGenerator(tenantNote(CrudOperationSet.all()),
            HistoryStrategy.SNAPSHOT, PROCESSOR).generate().toString();

        assertThat(code).contains(HOOK_SIGNATURE).contains(READ_THROUGH_SERVICE);
    }

    @Test
    void shouldRefuseExposedHistoryOnTenantScopedEntityWithoutFindById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(TenantRoutePrecondition.checkHistory(tenantNote(CrudOperationSet.of(SAVE_OP)), exposedHistory(),
            FakeSourceType.of(PACKAGE + '.' + ENTITY, SourceShape.RECORD, List.of(), List.of()), environment))
            .isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@TenantScoped")
            .contains(FIND_BY_ID);
    }

    @Test
    void shouldLeaveTheBlockingControllerUngatedWhenNotOwned() {

        final String code
            = new HistoryControllerClassGenerator(note(false), HistoryStrategy.SNAPSHOT, PROCESSOR).generate()
                .toString();

        assertThat(code).doesNotContain(SERVICE).doesNotContain(HOOK);
    }

    @Test
    void shouldResolveTheScopeAndReadTheRowWithItWhenOwnedAndReactive() {

        final String code
            = new ReactiveHistoryControllerClassGenerator(note(true), HistoryStrategy.SNAPSHOT, PROCESSOR).generate()
                .toString();

        assertThat(code).contains(VOID_HOOK + HOOK + PARAMETER)
            .contains("ownershipScopeResolver.scopeFor(ownershipPolicy)")
            .contains("service.findById(scope, UUID.fromString(id))")
            .contains(MISSING_STEP)
            .contains("this.ownershipPolicy = ownershipRegistry.policyFor(\"Note\").orElseThrow()");
    }

    @Test
    void shouldReadTheRowThroughTheTenantConfinedServiceWithoutAnOwnershipPolicyWhenTenantScopedAndReactive() {

        final String code = new ReactiveHistoryControllerClassGenerator(tenantNote(CrudOperationSet.all()),
            HistoryStrategy.SNAPSHOT, PROCESSOR).generate().toString();

        assertThat(code).contains(VOID_HOOK + HOOK + PARAMETER)
            .contains("ReactorFlow.toFlux(service.findById(UUID.fromString(id))).next()")
            .contains(MISSING_STEP);
        assertThat(code).as("no ownership policy exists for an entity nobody owns, so the start must not ask for one")
            .doesNotContain("policyFor")
            .doesNotContain("ownershipRegistry")
            .doesNotContain("ownershipScopeResolver");
    }

    @Test
    void shouldLeaveTheReactiveControllerUngatedWhenNotOwned() {

        final String code
            = new ReactiveHistoryControllerClassGenerator(note(false), HistoryStrategy.SNAPSHOT, PROCESSOR).generate()
                .toString();

        assertThat(code).doesNotContain(SERVICE).doesNotContain(HOOK);
    }

    private static EntityMetadata tenantNote(final CrudOperationSet operations) {

        return note(new PersistenceFlags(false, false, false, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL),
            OwnershipConfig.none()), operations);
    }

    private static EntityMetadata note(final boolean owned) {

        return note(owned, CrudOperationSet.all());
    }

    private static EntityMetadata note(final boolean owned, final CrudOperationSet operations) {

        final OwnershipConfig ownership;

        if (owned) {

            ownership = new OwnershipConfig(true, "owner", List.of(), true, "", "");
        } else {

            ownership = OwnershipConfig.none();
        }
        return note(PersistenceFlags.withOwnership(false, false, false, ownership), operations);
    }

    private static EntityMetadata note(final PersistenceFlags flags, final CrudOperationSet operations) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, "NoteEntity"),
                DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .api(operations, "/notes")
            .persistence("note", SourceKind.RECORD, flags, INHERITANCE, PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }

    @Test
    void shouldAcceptExposedHistoryOnOwnedEntityReadableById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(checkHistory(note(true), exposedHistory(), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    // The trail is scoped by reading the row through the entity's own by-id read; without one the scope
    // cannot be applied and the trail would be served to every caller the role matrix admits.
    @Test
    void shouldRefuseExposedHistoryOnOwnedEntityWithoutFindById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata withoutFindById = note(true, CrudOperationSet.of(SAVE_OP, "FIND_ALL"));

        assertThat(checkHistory(withoutFindById, exposedHistory(), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@History")
            .contains(FIND_BY_ID);
    }

    @Test
    void shouldAcceptUnexposedHistoryOnOwnedEntityWithoutFindById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata withoutFindById = note(true, CrudOperationSet.of(SAVE_OP));
        final HistoryConfig unexposed = new HistoryConfig(true, HistoryStrategy.SNAPSHOT, false, List.of());

        assertThat(checkHistory(withoutFindById, unexposed, environment)).isTrue();
    }

    @Test
    void shouldAcceptHistoryOnUnownedEntityWithoutFindById() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata unowned = note(false, CrudOperationSet.of(SAVE_OP));

        assertThat(checkHistory(unowned, exposedHistory(), environment)).isTrue();
    }

    private static HistoryConfig exposedHistory() {

        return new HistoryConfig(true, HistoryStrategy.SNAPSHOT, true, List.of());
    }

    private static boolean checkHistory(
        final EntityMetadata metadata, final HistoryConfig history, final FakeSourceEnvironment environment) {

        return OwnershipStorePrecondition.checkHistory(metadata, history,
            FakeSourceType.of(PACKAGE + '.' + ENTITY, SourceShape.RECORD, List.of(), List.of()), environment);
    }
}
