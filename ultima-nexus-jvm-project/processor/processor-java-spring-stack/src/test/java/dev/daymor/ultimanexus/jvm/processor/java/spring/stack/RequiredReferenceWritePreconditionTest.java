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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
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
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RequiredReferenceWritePrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RequiredReferenceWritePreconditionTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Carton";

    /** The referenced entity's name. */
    private static final String TARGET = "Pallet";

    /** The reference field. */
    private static final String FIELD = "pallet";

    /** The suffix of a generated entity. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The {@code @Nullable} annotation marking an optional reference. */
    private static final AnnotationSpec NULLABLE
        = AnnotationSpec.builder(ClassName.get("org.jspecify.annotations", "Nullable")).build();

    @Test
    void shouldRefuseRestCreateOfRequiredLazyReferenceUnderNoneTopologyOnStoreThatDoesNotReadIt() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = RequiredReferenceWritePrecondition.check(
            metadata(DtoTypology.SAME, CrudOperationSet.all(), reference(List.of()), OutputAdapterKind.JDBC), type(),
            environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("Carton requires pallet")
            .contains("@GenerateDto(mode = SINGLE)");
    }

    @Test
    void shouldAcceptRequiredLazyReferenceOnJpaWhichCarriesItAsAnIdReference() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = RequiredReferenceWritePrecondition
            .check(metadata(DtoTypology.SAME, CrudOperationSet.all(), reference(List.of())), type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptOptionalReference() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = RequiredReferenceWritePrecondition.check(
            metadata(DtoTypology.SAME, CrudOperationSet.all(), reference(List.of(NULLABLE))), type(), environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptEntityExposingNoRestWrite() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final CrudOperationSet reads = CrudOperationSet.of("FIND_BY_ID", "FIND_ALL", "DELETE_BY_ID");

        final boolean ok = RequiredReferenceWritePrecondition
            .check(metadata(DtoTypology.SAME, reads, reference(List.of())), type(), environment);

        assertThat(ok).as("rows are created elsewhere, so no REST write needs the reference").isTrue();
    }

    private static FakeSourceType type() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of());
    }

    private static PropertyDescriptor reference(final List<AnnotationSpec> annotations) {

        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                ClassName.get(PACKAGE_NAME, TARGET + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, TARGET), "cartons");
        return new PropertyDescriptor(FIELD, ClassName.get(PACKAGE_NAME, TARGET), annotations, false, false, false,
            relationship);
    }

    private static EntityMetadata metadata(
        final DtoTypology typology, final CrudOperationSet operations, final PropertyDescriptor reference) {

        return metadata(typology, operations, reference, OutputAdapterKind.JPA);
    }

    private static EntityMetadata metadata(
        final DtoTypology typology, final CrudOperationSet operations, final PropertyDescriptor reference,
        final OutputAdapterKind output) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(reference), List.of())
            .api(operations, "/cartons")
            .persistence("carton", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output)))
            .build();
    }
}
