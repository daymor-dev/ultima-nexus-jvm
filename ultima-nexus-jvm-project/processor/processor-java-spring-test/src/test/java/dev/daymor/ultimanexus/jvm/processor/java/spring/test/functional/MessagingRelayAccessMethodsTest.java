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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RoundDeclarations;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the relay suites of a store-free messaging entity: when
 * {@link MessagingRelayAccessMethods} applies, which commands it drives, and the
 * messaging functional test {@link EntityMessagingFunctionalTestEmitter} emits
 * for such an entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MessagingRelayAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIGNAL = "Signal";

    /** The probe entity's consumer bean-name prefix. */
    private static final String PREFIX = "signal";

    /** The save and update operations, without delete. */
    private static final CrudOperationSet SAVE_AND_UPDATE = CrudOperationSet.of("SAVE", "UPDATE_BY_ID");

    @Test
    void shouldApplyWhenStoreFreeMessagingEntityRelaysEachWrite() {

        assertThat(MessagingRelayAccessMethods.applies(relay(CrudOperationSet.all()))).isTrue();
    }

    @Test
    void shouldNotApplyWhenEntityPersistsItsWrites() {

        final EntityMetadata persisting
            = signalWith(CrudOperationSet.all(), new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING),
                EnumSet.of(OutputAdapterKind.JPA, OutputAdapterKind.MESSAGING)));

        assertThat(MessagingRelayAccessMethods.applies(persisting)).isFalse();
    }

    @Test
    void shouldNotApplyWhenStoreFreeOutputCallsHttpService() {

        final EntityMetadata httpRelay = signalWith(CrudOperationSet.all(),
            new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.HTTP)));

        assertThat(MessagingRelayAccessMethods.applies(httpRelay)).isFalse();
    }

    @Test
    void shouldDriveOnlyEnabledCommandsWhenDeleteIsNotExposed() {

        assertThat(MessagingRelayAccessMethods.consumerNames(relay(SAVE_AND_UPDATE), PREFIX))
            .containsExactly("signalSave", "signalUpdate");
    }

    @Test
    void shouldComposeOnlyEnabledSuitesWhenDeleteIsNotExposed() {

        assertThat(MessagingRelayAccessMethods.mixins(relay(SAVE_AND_UPDATE))).containsExactly(
            SpringTestClassNames.FT_MESSAGING_RELAY_SAVE_TEST, SpringTestClassNames.FT_MESSAGING_RELAY_UPDATE_TEST);
    }

    @Test
    void shouldEmitRelaySuitesWithoutTableHooksWhenStoreFreeMessagingEntity() {

        final JavaFile file = emitRelay();

        assertThat(String.valueOf(file)).as("a store-free relay gets a relay-shaped messaging functional test")
            .contains("FTMessagingRelaySaveTest", "FTMessagingRelayUpdateTest", "FTMessagingRelayDeleteTest")
            .contains("spring.cloud.function.definition=signalSave;signalUpdate;signalDelete")
            .contains("ultima-nexus.events.backend=spring")
            .contains("RelayEventRecorderTestConfig.class")
            .doesNotContain("DataSource")
            .doesNotContain("getTableName");
    }

    @Test
    void shouldSendTheTargetIdInTheUpdatePayloadWhenRelayUpdateIsEmitted() {

        final String emitted = String.valueOf(emitRelay());

        assertThat(emitted).as("an update payload is the full model, id included, as an Updated event carries it")
            .contains("public String getUpdatePayload(final String id)")
            .contains("return \"{\\\"id\\\":\\\"\" + id + \"\\\"}\";");
    }

    @Test
    void shouldCheckEveryCommandAgainstTheFailureRecorderWhenMessagingSuiteIsEmitted() {

        final String emitted = String.valueOf(emitRelay());

        assertThat(emitted).as("a refused command fails the suite instead of passing as a no-op")
            .contains("MessagingFailureRecorderTestConfig.class")
            .contains("public MessagingFailureRecorder getFailureRecorder()");
    }

    private static JavaFile emitRelay() {

        return EntityMessagingFunctionalTestEmitter.emit(relay(CrudOperationSet.all()), BulkConfig.disabled(),
            "processor", GenerateTestsConfig.TestProfileConfig.defaults(),
            new RoundDeclarations(List.of(), new FakeSourceEnvironment(), EntityGenerationExtensions.empty()));
    }

    private static EntityMetadata relay(final CrudOperationSet operations) {

        return signalWith(operations,
            new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.MESSAGING)));
    }

    private static EntityMetadata signalWith(final CrudOperationSet operations, final AdapterPlan plan) {

        final TypeName uuid = ClassName.get(UUID.class);
        return EntityMetadata.builder()
            .naming(PACKAGE, SIGNAL, ClassName.get(PACKAGE, SIGNAL), ClassName.get(PACKAGE, SIGNAL + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(), List.of())
            .api(operations, "/signals")
            .persistence(PREFIX, SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
