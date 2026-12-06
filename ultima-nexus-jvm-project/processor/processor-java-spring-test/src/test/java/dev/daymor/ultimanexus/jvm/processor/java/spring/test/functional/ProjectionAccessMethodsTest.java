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
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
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
 * Tests {@link ProjectionAccessMethods}: the seed helper of the named-projection suite writes through whatever the
 * generated test declares, so a reactive entity (no blocking repository bean, no entity manager) is seeded through
 * the application.
 */
class ProjectionAccessMethodsTest {

    /** The package of the entity. */
    private static final String PACKAGE = "com.example";

    /** The entity simple name. */
    private static final String SIMPLE_NAME = "Track";

    /** The repository field a blocking test declares. */
    private static final String REPOSITORY = "trackRepository";

    /** The seed helper under test. */
    private static final String SEED_METHOD = "seedProjectionRow";

    @Test
    void shouldSeedReactiveEntityThroughApplicationInsteadOfUndeclaredRepository() {

        final String seed = seedMethodOf(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)));

        assertThat(seed).doesNotContain(REPOSITORY).doesNotContain("em.").contains("requestClient().post()");
        assertThat(seed).contains("HttpSeededIds.readIdPath");
    }

    @Test
    void shouldSeedJpaEntityThroughItsRepository() {

        final String seed
            = seedMethodOf(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)));

        assertThat(seed).contains("trackRepository.save(com.example.TrackTestDataBuilder.aTrack()).getId().toString()");
    }

    @Test
    void shouldSeedReactiveEntityWithoutCreateThroughTheTemplate() {

        final String seed = seedMethodOf(
            new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC)),
            new ControllerSurfaceFlags.Writes(false, false, false, false, false));

        assertThat(seed).contains("r2dbcTemplate.insert(").doesNotContain(REPOSITORY);
    }

    @Test
    void shouldCountStatementsOnlyForAnEntityPersistedThroughJpa() {

        final ProjectionsPlan plan = plan();

        assertThat(ProjectionAccessMethods.countsStatements(metadata(jpa()), plan)).isTrue();
        assertThat(ProjectionAccessMethods.countsStatements(metadata(r2dbc()), plan)).isFalse();
        assertThat(ProjectionAccessMethods.countsStatements(metadata(jpa()), null)).isFalse();
    }

    @Test
    void shouldImportHibernateStatisticsOnlyWhenTheProjectionStatementCountApplies() {

        assertThat(StatisticsImportConfigs.forEntity(metadata(jpa()), flags(allWrites()), plans(plan()))).isNotEmpty();
        assertThat(StatisticsImportConfigs.forEntity(metadata(r2dbc()), flags(allWrites()), plans(plan()))).isEmpty();
    }

    private static AdapterPlan jpa() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));
    }

    private static AdapterPlan r2dbc() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));
    }

    private static ControllerSurfaceFlags.Writes allWrites() {

        return new ControllerSurfaceFlags.Writes(true, false, false, false, false);
    }

    private static ProjectionsPlan plan() {

        return new ProjectionsPlan(List.of(new ProjectionsPlan.Projection("summary", "summaries", List.of("id"))));
    }

    private static ReadSidePlans plans(final ProjectionsPlan projections) {

        return new ReadSidePlans(null, null, projections, new RelationPlans(null, null, Set.of()), null,
            new PatchStrategyPlan(null, "", null, "", "", null, null, null, null), null);
    }

    private static String seedMethodOf(final AdapterPlan adapterPlan) {

        return seedMethodOf(adapterPlan, new ControllerSurfaceFlags.Writes(true, false, false, false, false));
    }

    private static String seedMethodOf(final AdapterPlan adapterPlan, final ControllerSurfaceFlags.Writes writes) {

        final TypeSpec.Builder type = TypeSpec.classBuilder("TrackFT");
        final ProjectionsPlan plan = plan();

        ProjectionAccessMethods.addAll(type, metadata(adapterPlan), flags(writes), plan);

        return type.build().methodSpecs.stream()
            .filter(m -> SEED_METHOD.equals(m.name))
            .findFirst()
            .orElseThrow()
            .toString();
    }

    private static EntityMetadata metadata(final AdapterPlan adapterPlan) {

        final TypeName idType = TypeName.get(UUID.class);
        final ClassName track = ClassName.get(PACKAGE, SIMPLE_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, track, track)
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/tracks")
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }

    private static ControllerSurfaceFlags flags(final ControllerSurfaceFlags.Writes writes) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            new ControllerSurfaceFlags.Queries(false, false, false, false, false), writes,
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }
}
