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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for when {@link HttpDownstreamAccessMethods} applies the
 * downstream-service suite, which proves a refused call answers {@code 502}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HttpDownstreamAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SHIPMENT = "Shipment";

    @Test
    void shouldApplyWhenBlockingRestStackCallsDownstreamService() {

        final EntityMetadata metadata = shipmentWith(new AdapterPlan(EnumSet.of(InputAdapterKind.REST),
            EnumSet.of(OutputAdapterKind.JPA, OutputAdapterKind.HTTP)));

        assertThat(HttpDownstreamAccessMethods.applies(metadata, flags())).isTrue();
    }

    @Test
    void shouldApplyWhenReactiveRestStackCallsDownstreamService() {

        final EntityMetadata metadata = shipmentWith(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.HTTP_REACTIVE)));

        assertThat(HttpDownstreamAccessMethods.applies(metadata, flags())).isTrue();
    }

    @Test
    void shouldNotApplyWhenNoDownstreamServiceIsCalled() {

        final EntityMetadata metadata
            = shipmentWith(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)));

        assertThat(HttpDownstreamAccessMethods.applies(metadata, flags())).isFalse();
    }

    private static EntityMetadata shipmentWith(final AdapterPlan plan) {

        final TypeName uuid = ClassName.get(UUID.class);
        return EntityMetadata.builder()
            .naming(PACKAGE, SHIPMENT, ClassName.get(PACKAGE, SHIPMENT), ClassName.get(PACKAGE, SHIPMENT + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/shipments")
            .persistence("shipment", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(ControllerSurfaceFlags.Reads.NONE, ControllerSurfaceFlags.Queries.NONE,
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
