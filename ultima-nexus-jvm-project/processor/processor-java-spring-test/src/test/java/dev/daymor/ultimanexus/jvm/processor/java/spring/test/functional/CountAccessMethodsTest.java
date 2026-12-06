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
 * Unit tests for {@link CountAccessMethods}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CountAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Parcel";

    @Test
    void shouldCountStatementsWhenEntityIsStoredThroughJpa() {

        final AdapterPlan jpa = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

        assertThat(CountAccessMethods.applies(metadata(jpa), countedFlags())).isTrue();
    }

    @Test
    void shouldLeaveTheSuiteOutWhenEntityHasNoHibernateSession() {

        final AdapterPlan r2dbc
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

        assertThat(CountAccessMethods.applies(metadata(r2dbc), countedFlags())).isFalse();
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName parcel = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, parcel, parcel)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/parcels")
            .persistence("parcel", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static ControllerSurfaceFlags countedFlags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, true, false),
            new ControllerSurfaceFlags.Queries(false, true, false, false, true),
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
