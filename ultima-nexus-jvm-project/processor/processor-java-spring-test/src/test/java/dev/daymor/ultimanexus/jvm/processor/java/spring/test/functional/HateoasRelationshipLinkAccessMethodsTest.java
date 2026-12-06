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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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
 * Unit tests for the store gate of {@link HateoasRelationshipLinkAccessMethods}: the seed writes the related rows
 * through the store the entity is kept in, so the suite applies to JPA, JDBC, jOOQ and R2DBC entities and to no
 * entity without a relational store.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HateoasRelationshipLinkAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Berth";

    @ParameterizedTest
    @CsvSource({
        "JPA, true", "JDBC, true", "JOOQ, true", "R2DBC, true", "HTTP, false"
    })
    void shouldApplyWhenTheEntityIsKeptRelationally(final OutputAdapterKind output, final boolean expected) {

        // Arrange
        final HateoasRelationshipLinkPlan plan
            = new HateoasRelationshipLinkPlan("depot", ClassName.get(PACKAGE, "Depot"), "/depots/");

        // Act
        final boolean applies = HateoasRelationshipLinkAccessMethods.applies(metadata(output), flags(), plan);

        // Assert
        assertThat(applies).isEqualTo(expected);
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            new ControllerSurfaceFlags.Queries(false, false, false, false, true), ControllerSurfaceFlags.Writes.NONE,
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(false, false, true, false, false),
            new ControllerSurfaceFlags.Classpath(false, true, false, null));
    }

    private static EntityMetadata metadata(final OutputAdapterKind output) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName berth = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, berth, berth)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/berths")
            .persistence("berth", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)))
            .build();
    }
}
