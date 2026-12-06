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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the row {@link OnTheFlyFieldsAccessMethods} seeds for the {@code ?fields=} suite.
 *
 * <p>
 * An entity owned through a parent is readable only through that parent, and the projection is narrowed to what the
 * caller may read, so the seeded row must be stored with the parent every other seed gives it. A row stored without
 * one is nobody's and the projection rightly does not return it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OnTheFlyFieldsAccessMethodsTest {

    /** The package the probe entities live in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String STEP = "Step";

    /** The seeding method the suite implements. */
    private static final String SEED = "seedOnTheFlyRow";

    @Test
    void shouldSeedTheRowWithItsStoredParentsWhenItMustReferenceOne() {

        final String code = seeded(metadata(true));

        assertThat(code)
            .contains("com.example.StepTestDataBuilder.withStoredParents(emf, com.example.StepTestDataBuilder.aStep()");
    }

    @Test
    void shouldSeedThePlainRowWhenItReferencesNoParent() {

        final String code = seeded(metadata(false));

        assertThat(code).contains("com.example.StepTestDataBuilder.aStep().toBuilder()")
            .doesNotContain("withStoredParents");
    }

    private static String seeded(final EntityMetadata metadata) {

        final TypeSpec.Builder type = TypeSpec.classBuilder("StepFT");

        OnTheFlyFieldsAccessMethods.addAll(type, metadata, flags());
        assertThat(type.build().methodSpecs).extracting(method -> method.name).contains(SEED);
        return type.build().toString().replaceAll("\\s+", " ");
    }

    private static ControllerSurfaceFlags flags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            new ControllerSurfaceFlags.Queries(true, false, false, false, true),
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }

    private static EntityMetadata metadata(final boolean withParent) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName step = ClassName.get(PACKAGE, STEP);
        final ClassName parent = ClassName.get(PACKAGE, "Plan");
        final List<PropertyDescriptor> properties = new ArrayList<>();

        properties
            .add(new PropertyDescriptor("text", ClassName.get(String.class), List.of(), false, false, false, null));

        if (withParent) {

            properties.add(new PropertyDescriptor("plan", parent, List.of(), false, false, false, RelationshipDescriptor
                .simple(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE, "PlanEntity"), parent, "")));
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, STEP, step, ClassName.get(PACKAGE, "StepEntity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/steps")
            .persistence("step", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null))
            .build();
    }
}
