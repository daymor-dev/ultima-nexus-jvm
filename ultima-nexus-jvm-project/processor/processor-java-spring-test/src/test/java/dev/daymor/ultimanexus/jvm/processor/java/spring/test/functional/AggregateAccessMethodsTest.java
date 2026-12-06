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
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AggregateAccessMethods}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AggregateAccessMethodsTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String SIMPLE_NAME = "Parcel";

    /** The filterable {@code String} field the composition test narrows by. */
    private static final String LABEL = "label";

    /** The groupable {@code String} field. */
    private static final String DEPOT = "depot";

    /** The first seeded group value. */
    private static final String GROUP_ONE = "GroupAlpha";

    /** The second seeded group value. */
    private static final String GROUP_TWO = "GroupBeta";

    /** The codegen format rendering a string literal. */
    private static final String STRING_LITERAL = "$S";

    /** The test client a seed over HTTP posts through. */
    private static final String REQUEST_CLIENT = "requestClient()";

    /** The generated seed hook. */
    private static final String SEED_HOOK = "seedAggregateDataset";

    @Test
    void shouldPostRowCarryingGroupAndFilterValuesWhenEntityIsSeededOverHttp() {

        final String seed = seedBody(reactivePlan());

        assertThat(seed).contains("requestClient().post()")
            .contains("{\\\"label\\\":\\\"MatchA\\\",\\\"depot\\\":\\\"GroupAlpha\\\"}")
            .contains("{\\\"label\\\":\\\"Other\\\",\\\"depot\\\":\\\"GroupBeta\\\"}");
    }

    @Test
    void shouldAwaitEverySeededRowWhenEntityIsSeededOverHttp() {

        final String seed = seedBody(reactivePlan());

        assertThat(seed).contains("/aggregate?aggregate=count()").contains("isEqualTo(4)");
    }

    @Test
    void shouldSaveThroughRepositoryWhenEntityIsBlocking() {

        final String seed
            = seedBody(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)));

        assertThat(seed).contains("parcelRepository.save(").doesNotContain(REQUEST_CLIENT);
    }

    @Test
    void shouldInsertThroughAggregateTemplateWhenJdbcEntityCreatesNoRow() {

        final String seed
            = seedBody(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JDBC)), false);

        assertThat(seed).contains("jdbcTemplate.insert(com.example.ParcelTestDataBuilder.aParcel(0).toBuilder()")
            .contains("jdbcTemplate.insert(com.example.ParcelTestDataBuilder.aParcel(3).toBuilder()")
            .doesNotContain("emf")
            .doesNotContain("parcelRepository");
    }

    @Test
    void shouldInsertThroughEntityTemplateWhenReactiveEntityCreatesNoRow() {

        final String seed = seedBody(reactivePlan(), false);

        assertThat(seed).contains("r2dbcTemplate.insert(com.example.ParcelTestDataBuilder.aParcel(0).toBuilder()")
            .doesNotContain(REQUEST_CLIENT);
    }

    private static AdapterPlan reactivePlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));
    }

    private static String seedBody(final AdapterPlan adapterPlan) {

        return seedBody(adapterPlan, true);
    }

    private static String seedBody(final AdapterPlan adapterPlan, final boolean createsRows) {

        final TypeSpec.Builder test = TypeSpec.classBuilder(SIMPLE_NAME + "FT");
        final AggregatePlan plan = new AggregatePlan(DEPOT, CodeBlock.of(STRING_LITERAL, GROUP_ONE),
            CodeBlock.of(STRING_LITERAL, GROUP_TWO), GROUP_ONE, GROUP_TWO, LABEL);

        final EntityMetadata metadata = metadata(adapterPlan);

        AggregateAccessMethods.addAll(test, metadata, flags(createsRows), plan, FtStoreSeeding.of(metadata, PACKAGE));

        return test.methodSpecs.stream()
            .filter(method -> SEED_HOOK.equals(method.name))
            .map(MethodSpec::toString)
            .findFirst()
            .orElseThrow();
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName parcel = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, parcel, parcel)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(scalar(LABEL), scalar(DEPOT)), List.of())
            .api(CrudOperationSet.all(), "/parcels")
            .persistence("parcel", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static PropertyDescriptor scalar(final String name) {

        return new PropertyDescriptor(name, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static ControllerSurfaceFlags flags(final boolean createsRows) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(false, false, true, false),
            new ControllerSurfaceFlags.Queries(true, false, true, false, true),
            new ControllerSurfaceFlags.Writes(createsRows, false, false, false, false),
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
