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
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a transition may be reserved to a party only on an entity that names a second subject, and only when the
 * transition is a type-level one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StateMachinePartyPreconditionTest {

    /** The text {@code PlaylistShare}, which several cases share. */
    private static final String SHARE = "PlaylistShare";

    /** The text {@code INVITED}, which several cases share. */
    private static final String INVITED = "INVITED";

    /** The text {@code accept}, which several cases share. */
    private static final String ACCEPT = "accept";

    /** The text {@code invitee}, which several cases share. */
    private static final String INVITEE = "invitee";

    /** The package the fixture lives in. */
    private static final String PACKAGE = "com.example";

    @Test
    void shouldAcceptOnePartyReservationOnOneTwoPartyEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(build(INVITEE, transition(TransitionDescriptor.PARTY, null)), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptTheDefaultPartyOnAnyEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(build("", transition(TransitionDescriptor.EITHER, null)), environment)).isTrue();
    }

    @Test
    void shouldRefuseOnePartyReservationWithoutOneSecondSubject() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(build("", transition(TransitionDescriptor.OWNER, null)), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("alsoReadableBy");
    }

    @Test
    void shouldAcceptOnePartyReservationOnOneMethodBackedTransition() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(build(INVITEE, transition(TransitionDescriptor.PARTY, ACCEPT)), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static TransitionDescriptor transition(final String by, final String method) {

        return new TransitionDescriptor(INVITED, ACCEPT, "ACCEPTED", "", method, "", false, by);
    }

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return StateMachinePrecondition.check(metadata,
            FakeSourceType.of(PACKAGE + ".PlaylistShare", SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static EntityMetadata build(final String alsoReadableBy, final TransitionDescriptor transition) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoTypology typology
            = DtoTypology.single(ClassName.get(PACKAGE, "PlaylistShareDto"), ClassName.get(PACKAGE, SHARE),
                ClassName.get(PACKAGE, "PlaylistShareDtoMapper"), ClassName.get(PACKAGE, "PlaylistShareEntityMapper"));
        final OwnershipConfig ownership
            = new OwnershipConfig(true, "inviter", List.of(), false, "", "", alsoReadableBy, List.of());

        return EntityMetadata.builder()
            .naming(PACKAGE, SHARE, ClassName.get(PACKAGE, SHARE), ClassName.get(PACKAGE, "PlaylistShareEntity"),
                typology)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/playlist-shares")
            .persistence("playlist_share", SourceKind.RECORD,
                PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(), List.of())
            .stateMachine(new StateMachineDescriptor("status", ClassName.get(PACKAGE, "ShareStatus"), false,
                List.of(transition), INVITED))
            .adapterPlan(
                new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();
    }
}
