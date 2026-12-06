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

import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BatchRecordPrecondition} verifying that an entity with no
 * batch annotation, or one whose DTO topology is not {@code SAME}, passes the
 * check without a diagnostic, that a database load on a {@code NONE}-topology
 * entity is refused, and that a custom job — whose items the application's own
 * reader builds — is not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchRecordPreconditionTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** The package every batch annotation lives in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation.";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Waybill";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "WaybillEntity";

    /** The REST base path. */
    private static final String PATH = "/waybills";

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldPassWhenNoBatchAnnotationPresent() {

        final FakeSourceType type = sourceType();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = BatchRecordPrecondition.check(sameTopologyMetadata(), type, environment);

        assertThat(ok).as("no batch job is inert").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldPassWhenTopologyIsNotSame() {

        final FakeSourceType type = sourceType();
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = BatchRecordPrecondition.check(splitTopologyMetadata(), type, environment);

        assertThat(ok).as("split topology is inert").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRejectLoadWhenTopologyIsSame() {

        final FakeSourceType type = sourceType().withAnnotation(
            FakeSourceAnnotation.of(ANNOTATION_PACKAGE + "BatchLoad").with("query", "SELECT * FROM legacy_waybill"));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = BatchRecordPrecondition.check(sameTopologyMetadata(), type, environment);

        assertThat(ok).as("a load binds source rows onto a DTO the NONE topology lacks").isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@BatchLoad")
            .contains(ENTITY_NAME);
    }

    @Test
    void shouldPassCustomJobWhenTopologyIsSame() {

        final FakeSourceType type = sourceType().withAnnotation(FakeSourceAnnotation.of(ANNOTATION_PACKAGE + "BatchJob")
            .with("name", "reindex")
            .with("reader", "waybillReader")
            .with("writer", "waybillWriter"));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = BatchRecordPrecondition.check(sameTopologyMetadata(), type, environment);

        assertThat(ok).as("a custom job's items are built by the application's reader").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static FakeSourceType sourceType() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of());
    }

    private static EntityMetadata sameTopologyMetadata() {

        return metadata(DtoTypology.SAME);
    }

    private static EntityMetadata splitTopologyMetadata() {

        return metadata(DtoTypology.split(ClassName.get(PACKAGE_NAME, "WaybillRequest"),
            ClassName.get(PACKAGE_NAME, "WaybillResponse"), null, ClassName.get(PACKAGE_NAME, "WaybillModel"),
            ClassName.get(PACKAGE_NAME, "WaybillDtoMapper"), ClassName.get(PACKAGE_NAME, "WaybillEntityMapper")));
    }

    private static EntityMetadata metadata(final DtoTypology typology) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("waybill", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
