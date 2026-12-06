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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventDeliveryPhase;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for when the generated service weaves an {@code @Events} publish,
 * and when it leaves publishing to an output adapter that already publishes
 * each write.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceEventWeaveTest {

    /** The service-level publish statement the weave emits. */
    private static final String SERVICE_PUBLISH = "eventPublisher.publish";

    @Test
    void shouldPublishFromServiceWhenEntityPersistsItsWrites() {

        final String code
            = generate(GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), eventsContext()));

        assertThat(code).contains(SERVICE_PUBLISH);
    }

    @Test
    void shouldLeavePublishingToOutputAdapterWhenStoreFreeMessagingRelaysEachWrite() {

        final String code
            = generate(GeneratorTestHelper.storeFreeMessagingMetadata(CrudOperationSet.all(), eventsContext()));

        assertThat(code).as("the relaying output adapter publishes each change, so the service must not")
            .doesNotContain("EventPublisherPort")
            .doesNotContain(SERVICE_PUBLISH);
    }

    private static String generate(final EntityMetadata metadata) {

        return new ServiceClassGenerator(metadata, GeneratorTestHelper.PROCESSOR_NAME).generate().toString();
    }

    private static DtoContext eventsContext() {

        return new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(),
            new EventsConfig(true, EnumSet.allOf(EventOperation.class), EventDeliveryPhase.AFTER_COMMIT, false, false));
    }
}
