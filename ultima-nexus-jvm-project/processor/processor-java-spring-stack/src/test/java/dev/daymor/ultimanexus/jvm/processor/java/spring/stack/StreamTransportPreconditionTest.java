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
import java.util.Map;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link StreamTransportPrecondition} refuses {@code @ExposeStream} on an entity whose row ownership or
 * field masking the feed could not apply: each change event carries the row's snapshot to every subscriber.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StreamTransportPreconditionTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The streamed entity's simple name. */
    private static final String NOTE_NAME = "Note";

    @Test
    void shouldAcceptStreamedEntityThatIsNeitherOwnedNorMasked() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(note(OwnershipConfig.none(), SecurityConfig.bare()), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptStreamedEntityThatIsOwnedBecauseTheFeedNarrowsToTheCaller() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final OwnershipConfig owned = new OwnershipConfig(true, "owner", List.of(), true, "", "");

        assertThat(check(note(owned, SecurityConfig.bare()), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseStreamedEntityWithFieldLevelAccess() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final SecurityConfig fieldAccess = withFieldAccess(SecurityConfig.bare());

        assertThat(check(note(OwnershipConfig.none(), fieldAccess), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("fieldAccess");
    }

    private static SecurityConfig withFieldAccess(final SecurityConfig base) {

        return new SecurityConfig(base.enabled(), base.roleMatrix(), base.preAuth(), true, base.csrfMode(), base.cors(),
            Map.of());
    }

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return StreamTransportPrecondition.check(metadata,
            FakeSourceType.of(PACKAGE + '.' + NOTE_NAME, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static EntityMetadata note(final OwnershipConfig ownership, final SecurityConfig security) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoContext context = new DtoContext(DtoContext.DEFAULT.dtoConfig(), DtoContext.DEFAULT.naming(), security,
            DtoContext.DEFAULT.observedConfig(), DtoContext.DEFAULT.loggedConfig(), DtoContext.DEFAULT.cachedConfig(),
            new EventsConfig(true, EnumSet.allOf(EventOperation.class), EventDeliveryPhase.AFTER_COMMIT, false, false));

        return EntityMetadata.builder()
            .naming(PACKAGE, NOTE_NAME, ClassName.get(PACKAGE, NOTE_NAME), ClassName.get(PACKAGE, "NoteEntity"),
                DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .dtoContext(context)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.STREAM), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
