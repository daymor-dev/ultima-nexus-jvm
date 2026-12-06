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
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.UiFieldDeclaration;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceMethod;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the builder a client-bound web form needs of a related type.
 *
 * <p>
 * A typed client writes a relationship as the related type, built from the chosen identifier through its static
 * {@code builder()}; a type without one would fail on the first submitted form, so the declaration is refused when
 * the code is compiled instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendPickerBuilderTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Track";

    /** The related entity's simple name. */
    private static final String ALBUM_TYPE = "Album";

    /** The relationship's field name. */
    private static final String ALBUM = "album";

    /** The related property that labels a row. */
    private static final String TITLE = "title";

    /** The annotation generating a typed client. */
    private static final String GENERATE_CLIENT = "dev.daymor.ultimanexus.jvm.annotation.GenerateClient";

    /** Lombok's builder annotation. */
    private static final String LOMBOK_BUILDER = "lombok.Builder";

    /** The text type. */
    private static final String STRING = "java.lang.String";

    /** The entity's REST path and directive name. */
    private static final String TRACKS = "tracks";

    /** The suffix of a generated entity type. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldRefuseClientBoundRelationshipWhoseRelatedTypeOffersNoBuilder() {

        final List<String> errors = errorsFor(related());

        assertThat(errors).singleElement()
            .asString()
            .contains("\"album\"")
            .contains("static builder()")
            .contains("Album does not offer");
    }

    @Test
    void shouldAcceptRelatedTypeWithLombokBuilder() {

        assertThat(errorsFor(related().withAnnotation(FakeSourceAnnotation.of(LOMBOK_BUILDER)))).isEmpty();
    }

    @Test
    void shouldAcceptRelatedTypeDeclaringItsOwnStaticBuilder() {

        final FakeSourceMethod builder = FakeSourceMethod.of("builder", "com.example.music.Album.Builder").asStatic();
        final FakeSourceType album = FakeSourceType
            .withProperties(PACKAGE_NAME + '.' + ALBUM_TYPE, SourceShape.CONCRETE_CLASS,
                List.of(FakeSourceProperty.of(TITLE, STRING)), List.of(builder))
            .withAnnotation(FakeSourceAnnotation.of(GENERATE_CLIENT));

        assertThat(errorsFor(album)).isEmpty();
    }

    private static FakeSourceType related() {

        return FakeSourceType
            .withProperties(PACKAGE_NAME + '.' + ALBUM_TYPE, SourceShape.RECORD,
                List.of(FakeSourceProperty.of(TITLE, STRING)), List.of())
            .withAnnotation(FakeSourceAnnotation.of(GENERATE_CLIENT));
    }

    private static List<String> errorsFor(final FakeSourceType album) {

        final FrontendDirective directive = FrontendDirective
            .of(TRACKS, FrontendDirective.CLIENT_ACCESS, List.of(FrontendViewModel.HTMX), false, false)
            .withShape(FrontendViewShape.of(List.of(), List.of(), List.of(), 0, List.of()))
            .withFields(Map.of(ALBUM, new UiFieldDeclaration("", "", TITLE)));
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive,
            null, null, null);
        final PropertyDescriptor property
            = new PropertyDescriptor(ALBUM, ClassName.get(PACKAGE_NAME, ALBUM_TYPE), List.of(), false, false, false,
                RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                    ClassName.get(PACKAGE_NAME, ALBUM_TYPE + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, ALBUM_TYPE),
                    TRACKS));
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(property), List.of())
            .adapterPlan(plan)
            .build();
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()))
            .withType(album)
            .build();

        FrontendViewShapeValidator.validate(metadata, FrontendViewModel.of(metadata, Set.of()), QueryConfig.disabled(),
            environment);
        return environment.recorded().errors().stream().map(Object::toString).toList();
    }
}
