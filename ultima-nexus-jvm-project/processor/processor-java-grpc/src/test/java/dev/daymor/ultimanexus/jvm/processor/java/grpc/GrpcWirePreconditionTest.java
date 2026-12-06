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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that every DTO topology is accepted for an {@code @ExposeGrpc}
 * entity, on either stack, and that the one wire shape the service cannot
 * bind — a supplied DTO class that is not a record — is refused with its
 * reason.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcWirePreconditionTest {

    /** The qualified name of a user-supplied unified DTO. */
    private static final String SUPPLIED_DTO = "com.example.OrderView";

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return GrpcExposurePrecondition.check(metadata,
            FakeSourceType.of(GrpcFixtures.sourceType().canonicalName(), SourceShape.RECORD, List.of(), List.of()),
            environment);
    }

    private static EntityMetadata withSuppliedDto() {

        final DtoTypology single = GrpcFixtures.singleTypology();
        final DtoTypology typology = DtoTypology.single(ClassName.bestGuess(SUPPLIED_DTO), GrpcFixtures.sourceType(),
            single.dtoMapperType(), single.entityMapperType());
        final DtoConfig config = new DtoConfig(DtoConfig.Mode.SINGLE,
            new DtoConfig.UserSuppliedClasses("", "", "", SUPPLIED_DTO, "", "", ""), ValidationGroupsConfig.NONE);
        return GrpcFixtures.topology(GrpcFixtures.fullPlan(), List.of(), typology, config);
    }

    @Test
    void shouldAcceptGeneratedDtoOnTheBlockingStack() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = check(GrpcFixtures.withGeneratedDto(GrpcFixtures.fullPlan()), environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptGeneratedSplitRecordsOnTheReactiveStack() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata = GrpcFixtures.topology(GrpcFixtures.reactivePlan(), List.of(),
            GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);

        final boolean accepted = check(metadata, environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptSuppliedDtoWhenItIsRecord() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(SUPPLIED_DTO, SourceShape.RECORD, List.of(), List.of()))
            .build();

        final boolean accepted = check(withSuppliedDto(), environment);

        assertThat(accepted).isTrue();
    }

    @Test
    void shouldRefuseSuppliedDtoNamingItWhenItIsNotRecord() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(SUPPLIED_DTO, SourceShape.CONCRETE_CLASS, List.of(), List.of()))
            .build();

        final boolean accepted = check(withSuppliedDto(), environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains(SUPPLIED_DTO)
            .contains("canonical constructor");
    }
}
