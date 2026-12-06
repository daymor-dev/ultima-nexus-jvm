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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AggregateControllerSliceTestEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AggregateControllerSliceTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Sprocket";

    @Test
    void shouldComposeAggregateMixinWhenBlockingEntityAggregates() {

        final String code = emitted(blockingPlan(), true);

        assertThat(code)
            .contains("public final class SprocketAggregateControllerIT implements " + "MvcControllerAggregateTest")
            .contains("@WebMvcTest(")
            .contains("return \"aggregate=count()\";");
    }

    @Test
    void shouldStubTypedAggregateOnInputAdapterWhenBlockingEntityAggregates() {

        final String code = emitted(blockingPlan(), true);

        assertThat(code).contains(".given(sprocketInputAdapter).aggregateFiltered(")
            .contains("BDDMockito.any(SprocketAggregateRequest.class)")
            .contains("BDDMockito.any(SprocketFilterRequest.class)");
    }

    @Test
    void shouldSkipSliceWhenEntityIsReactive() {

        final JavaFile file = emit(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)), true);

        assertThat(file).isNull();
    }

    @Test
    void shouldSkipSliceWhenAggregateSurfaceIsAbsent() {

        final JavaFile file = emit(blockingPlan(), false);

        assertThat(file).isNull();
    }

    private static AdapterPlan blockingPlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));
    }

    private static String emitted(final AdapterPlan plan, final boolean aggregated) {

        final JavaFile file = emit(plan, aggregated);

        assertThat(file).isNotNull();
        return String.valueOf(file);
    }

    private static @Nullable JavaFile emit(final AdapterPlan plan, final boolean aggregated) {

        return AggregateControllerSliceTestEmitter.emit(
            FakeSourceType.of(PACKAGE + '.' + SIMPLE_NAME, SourceShape.RECORD, List.of(), List.of()), metadata(plan),
            flags(aggregated), "test.Processor", GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata metadata(final AdapterPlan plan) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName sprocket = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, sprocket, sprocket)
            .idTypeInfo(idType, idType)
            .propertyCatalog(
                List.of(
                    new PropertyDescriptor("label", ClassName.get(String.class), List.of(), false, false, false, null)),
                List.of())
            .api(CrudOperationSet.all(), "/sprockets")
            .persistence("sprocket", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static ControllerSurfaceFlags flags(final boolean aggregated) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, true, false),
            new ControllerSurfaceFlags.Queries(true, false, aggregated, false, true),
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
