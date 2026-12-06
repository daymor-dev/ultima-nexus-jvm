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
import java.util.Optional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Tests that {@link GrpcWireShapes} resolves the same request and response
 * records the REST controller binds, for every DTO topology.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcWireShapesTest {

    /** The read-only property, kept off every request record. */
    private static final String STATUS = "status";

    /** The write-only property, kept off every response record. */
    private static final String SECRET = "secret";

    /** The framework annotation narrowing a property's DTO membership. */
    private static final String DTO_FIELD = "dev.daymor.ultimanexus.jvm.annotation.DtoField";

    /** The qualified name of a user-supplied request class. */
    private static final String SUPPLIED_REQUEST = "com.example.CreateOrder";

    /** The component a supplied request record adds. */
    private static final String PRIORITY = "priority";

    /** The string type every property of the showcase source declares. */
    private static final String STRING_TYPE = "java.lang.String";

    private static List<PropertyDescriptor> properties() {

        return List.of(GrpcFixtures.scalarProperty(), GrpcFixtures.propertyOf(STATUS, ClassName.get(String.class)),
            GrpcFixtures.propertyOf(SECRET, ClassName.get(String.class)));
    }

    private static FakeSourceEnvironment.Builder sourceEnvironmentBuilder() {

        final FakeSourceType source
            = FakeSourceType.withProperties(GrpcFixtures.sourceType().canonicalName(), SourceShape.RECORD,
                List.of(FakeSourceProperty.of(GrpcFixtures.SCALAR_FIELD, STRING_TYPE),
                    FakeSourceProperty.of(STATUS, STRING_TYPE)
                        .withAnnotation(FakeSourceAnnotation.of(DTO_FIELD).with("readOnly", true)),
                    FakeSourceProperty.of(SECRET, STRING_TYPE)
                        .withAnnotation(FakeSourceAnnotation.of(DTO_FIELD).with("writeOnly", true))),
                List.of());
        return FakeSourceEnvironment.builder().withType(source);
    }

    private static List<String> names(final GrpcWireRecord wireRecord) {

        return wireRecord.components().stream().map(PropertyDescriptor::fieldName).toList();
    }

    private static DtoConfig suppliedRequest() {

        return new DtoConfig(DtoConfig.Mode.SPLIT,
            new DtoConfig.UserSuppliedClasses(SUPPLIED_REQUEST, "", "", "", "", "", ""), ValidationGroupsConfig.NONE);
    }

    private static EntityMetadata withSuppliedRequest() {

        final DtoTypology split = GrpcFixtures.splitTypology();
        final DtoTypology typology
            = DtoTypology.split(ClassName.bestGuess(SUPPLIED_REQUEST), split.responseTypeOr(GrpcFixtures.sourceType()),
                null, GrpcFixtures.sourceType(), split.dtoMapperType(), split.entityMapperType());
        return GrpcFixtures.topology(GrpcFixtures.fullPlan(), properties(), typology, suppliedRequest());
    }

    @Test
    void shouldBindTheEntityWhenNoTopologyIsDeclared() {

        final EntityMetadata metadata = GrpcFixtures.metadata(GrpcFixtures.fullPlan(), properties());

        final Optional<GrpcWireShape> wire = GrpcWireShapes.resolve(metadata, null);

        assertThat(wire).containsSame(GrpcWireShape.entity());
        assertThat(wire.orElseThrow().mapped()).isFalse();
    }

    @Test
    void shouldBindOneRecordBothWaysWhenTheTopologyIsSingle() {

        final EntityMetadata metadata = GrpcFixtures.topology(GrpcFixtures.fullPlan(), properties(),
            GrpcFixtures.singleTypology(), DtoConfig.DEFAULT);

        final GrpcWireShape wire = GrpcWireShapes.resolve(metadata, sourceEnvironmentBuilder().build()).orElseThrow();

        assertThat(wire.request()).isSameAs(wire.response());
        assertThat(wire.request().type()).isEqualTo(ClassName.get(GrpcFixtures.PACKAGE_NAME, "OrderDto"));
        assertThat(names(wire.request())).containsExactly(GrpcWireShape.ID_COMPONENT, GrpcFixtures.SCALAR_FIELD, STATUS,
            SECRET);
    }

    @Test
    void shouldKeepTheIdAndTheReadOnlyFieldOffTheRequestWhenTheTopologyIsSplit() {

        final EntityMetadata metadata = GrpcFixtures.topology(GrpcFixtures.fullPlan(), properties(),
            GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);

        final GrpcWireShape wire = GrpcWireShapes.resolve(metadata, sourceEnvironmentBuilder().build()).orElseThrow();

        assertThat(names(wire.request())).containsExactly(GrpcFixtures.SCALAR_FIELD, SECRET);
        assertThat(names(wire.response())).containsExactly(GrpcWireShape.ID_COMPONENT, GrpcFixtures.SCALAR_FIELD,
            STATUS);
    }

    @Test
    void shouldReadTheComponentsOfSuppliedRecordWhenRequestClassIsSupplied() {

        final FakeSourceEnvironment environment
            = sourceEnvironmentBuilder()
                .withType(
                    FakeSourceType
                        .withProperties(SUPPLIED_REQUEST, SourceShape.RECORD,
                            List.of(FakeSourceProperty.of(GrpcFixtures.SCALAR_FIELD, STRING_TYPE),
                                FakeSourceProperty.of(PRIORITY, "java.lang.Integer")),
                            List.of()))
                .build();

        final GrpcWireShape wire = GrpcWireShapes.resolve(withSuppliedRequest(), environment).orElseThrow();

        assertThat(wire.request().type()).isEqualTo(ClassName.bestGuess(SUPPLIED_REQUEST));
        assertThat(wire.request().components()).extracting(PropertyDescriptor::fieldName, PropertyDescriptor::type)
            .containsExactly(tuple(GrpcFixtures.SCALAR_FIELD, TypeName.get(String.class)),
                tuple(PRIORITY, TypeName.get(Integer.class)));
    }

    @Test
    void shouldResolveNothingAndNameTheClassWhenSuppliedClassIsNotRecord() {

        final FakeSourceEnvironment environment = sourceEnvironmentBuilder()
            .withType(FakeSourceType.of(SUPPLIED_REQUEST, SourceShape.CONCRETE_CLASS, List.of(), List.of()))
            .build();
        final EntityMetadata metadata = withSuppliedRequest();

        final Optional<GrpcWireShape> wire = GrpcWireShapes.resolve(metadata, environment);

        assertThat(wire).isEmpty();
        assertThat(GrpcWireShapes.unsupportedClasses(metadata, environment)).containsExactly(SUPPLIED_REQUEST);
    }

    @Test
    void shouldResolveNothingWhenTheSourceDeclarationCannotBeFound() {

        final EntityMetadata metadata = GrpcFixtures.topology(GrpcFixtures.fullPlan(), properties(),
            GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);

        final Optional<GrpcWireShape> wire = GrpcWireShapes.resolve(metadata, new FakeSourceEnvironment());

        assertThat(wire).isEmpty();
    }

    @Test
    void shouldHandTheEntityShapeWithoutResolvingWhenNoGrpcServiceIsPublished() {

        final EntityMetadata metadata
            = GrpcFixtures.topology(AdapterPlan.DEFAULT, properties(), GrpcFixtures.splitTypology(), DtoConfig.DEFAULT);

        final GrpcWireShape wire = GrpcWireShapes.required(metadata, null);

        assertThat(wire.mapped()).isFalse();
    }
}
