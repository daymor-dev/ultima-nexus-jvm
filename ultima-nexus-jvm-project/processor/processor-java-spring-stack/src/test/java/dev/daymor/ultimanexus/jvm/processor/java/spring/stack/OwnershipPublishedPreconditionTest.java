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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link OwnershipStorePrecondition} accepts a published flag only
 * where it names a boolean property of the entity itself.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipPublishedPreconditionTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The owned entity's simple name. */
    private static final String NOTE_NAME = "Note";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The published-flag property. */
    private static final String PUBLISHED = "shared";

    @Test
    void shouldAcceptPublishedFlagNamingBooleanProperty() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(publishing(PUBLISHED, TypeName.BOOLEAN), environment)).isTrue();
        assertThat(check(publishing(PUBLISHED, TypeName.BOOLEAN.box()), environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefusePublishedFlagNamingNonBooleanProperty() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(publishing(PUBLISHED, ClassName.get(String.class)), environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("publishedProperty = \"shared\"")
            .contains("boolean property");
    }

    @Test
    void shouldRefusePublishedFlagNamingNoProperty() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata
            = build(new OwnershipConfig(true, OWNER, List.of(), true, "missing", ""), List.of(stringProperty(OWNER)));

        assertThat(check(metadata, environment)).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("\"missing\"");
    }

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return OwnershipStorePrecondition.check(metadata,
            FakeSourceType.of(PACKAGE + '.' + NOTE_NAME, SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static EntityMetadata publishing(final String property, final TypeName type) {

        return build(new OwnershipConfig(true, OWNER, List.of(), true, property, ""), List.of(stringProperty(OWNER),
            new PropertyDescriptor(property, type, List.of(), false, false, false, null)));
    }

    private static PropertyDescriptor stringProperty(final String name) {

        return new PropertyDescriptor(name, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static EntityMetadata build(final OwnershipConfig ownership, final List<PropertyDescriptor> properties) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final DtoTypology typology
            = DtoTypology.single(ClassName.get(PACKAGE, "NoteDto"), ClassName.get(PACKAGE, NOTE_NAME),
                ClassName.get(PACKAGE, "NoteDtoMapper"), ClassName.get(PACKAGE, "NoteEntityMapper"));

        return EntityMetadata.builder()
            .naming(PACKAGE, NOTE_NAME, ClassName.get(PACKAGE, NOTE_NAME), ClassName.get(PACKAGE, "NoteEntity"),
                typology)
            .idTypeInfo(uuid, uuid)
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
