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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionColumn;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionDescriptor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link KmpProjectionGenerator}: the client of a named projection decodes into a Kotlin peer of the Java
 * record, declared under the record's qualified name.
 */
class KmpProjectionGeneratorTest {

    /** The package of the entity and its projection. */
    private static final String PACKAGE = "com.example.track";

    /** The entity simple name. */
    private static final String ENTITY = "Track";

    /** A component name. */
    private static final String TITLE = "title";

    /** The package of the id type, which must not leak into the Kotlin peer. */
    private static final String JAVA_UTIL = "java.util";

    /** The id type. */
    private static final ClassName UUID_TYPE = ClassName.get(JAVA_UTIL, "UUID");

    /** The projection's simple name. */
    private static final String SUMMARY = "TrackSummary";

    @Test
    void shouldDeclareSerializableDataClassUnderJavaRecordQualifiedName() {

        final KmpProjectionGenerator generator
            = generator(List.of(new KmpProjectionGenerator.Component("id", UUID_TYPE),
                new KmpProjectionGenerator.Component(TITLE, ClassName.get(String.class))));

        final String source = generator.generate();

        assertThat(generator.packageName()).isEqualTo(PACKAGE);
        assertThat(generator.fileName()).isEqualTo(SUMMARY + ".kt");
        assertThat(source).startsWith("package " + PACKAGE)
            .contains("import kotlinx.serialization.Serializable")
            .contains("@Serializable")
            .contains("public data class " + SUMMARY + "(");
    }

    @Test
    void shouldRenderEveryComponentNullableWithDefaultSoAbsentFieldStillDecodes() {

        final String source = generator(List.of(new KmpProjectionGenerator.Component("id", UUID_TYPE),
            new KmpProjectionGenerator.Component("durationSeconds", TypeName.INT.box()))).generate();

        assertThat(source).contains("    val id: String? = null,").contains("    val durationSeconds: Int? = null,");
    }

    @Test
    void shouldNameNoServerSideType() {

        final String source
            = generator(List.of(new KmpProjectionGenerator.Component(TITLE, ClassName.get(String.class)))).generate();

        assertThat(source).doesNotContain("jakarta").doesNotContain(JAVA_UTIL).doesNotContain("Projection<");
    }

    private static KmpProjectionGenerator generator(final List<KmpProjectionGenerator.Component> components) {

        final ProjectionDescriptor descriptor = new ProjectionDescriptor(ClassName.get(PACKAGE, SUMMARY), "summaries",
            "summary", List.of(new ProjectionColumn(TITLE, "c.title")), Set.of());
        return new KmpProjectionGenerator(metadata(), descriptor, components);
    }

    private static EntityMetadata metadata() {

        final TypeName idType = UUID_TYPE;
        final ClassName track = ClassName.get(PACKAGE, ENTITY);

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, track, ClassName.get(PACKAGE, "TrackEntity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "tracks")
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .build();
    }
}
