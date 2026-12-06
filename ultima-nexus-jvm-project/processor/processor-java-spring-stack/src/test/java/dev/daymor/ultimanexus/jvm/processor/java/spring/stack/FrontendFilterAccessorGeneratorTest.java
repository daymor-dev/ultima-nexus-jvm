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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FieldLink;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldPresentation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ListFacet;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryableProperty;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the filter accessor a generated web list reads its filters through.
 *
 * <p>
 * The selection must reach the backend as {@code IN} criteria — through the service in process, or as the typed
 * filter record a client sends — and a relationship's choices must be read through the related entity's own
 * service or client, labelled by the named property. Each case asserts one of those in the emitted source.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendFilterAccessorGeneratorTest {

    /** The fixture entity's package. */
    private static final String PACKAGE_NAME = "com.example.news";

    /** The fixture entity's simple name. */
    private static final String ENTITY = "Bulletin";

    /** The enum filter. */
    private static final String URGENCY = "urgency";

    /** The to-many filter. */
    private static final String TOPICS = "topics";

    /** The related entity's simple name. */
    private static final String TOPIC = "Topic";

    /** The fixture's route, and the inverse field on its target. */
    private static final String ROUTE = "bulletins";

    /** The enum's simple name. */
    private static final String URGENCY_TYPE = "Urgency";

    /** The suffix the generated entity types carry. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The identifier type of both entities. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    /** The single operator every facet filters with. */
    private static final Set<String> IN = Set.of("IN");

    @Test
    void shouldSendTheSelectionAsInCriteriaThroughTheService() {

        final String source = generate("");

        assertThat(source).contains("FilterCriterion.in(\"urgency\", Operator.IN")
            .contains("map(value -> Urgency.valueOf(value))")
            .contains("FilterCriterion.in(\"topics.id\", Operator.IN")
            .contains("map(value -> UUID.fromString(value))")
            .contains("delegate.findAll(new FilterRequest(criteria, false)");
    }

    @Test
    void shouldReadTheRelatedRowsThroughTheirOwnServiceLabelledByTheNamedProperty() {

        final String source = generate("");

        assertThat(source).contains("private final TopicService topicsOptions;")
            .contains("FrontendOptions.of(topicsOptions.findAll(), \"name\")")
            .contains("FrontendOptions.of(Urgency.class)");
    }

    @Test
    void shouldBuildTheTypedFilterRecordWhenTheViewIsClientBound() {

        final String source = generate(FrontendDirective.CLIENT_ACCESS);

        assertThat(source).contains("delegate.findAll(new BulletinFilterRequest(")
            .contains("new TopicClient(transport)")
            .contains("topicsOptions.findAll(TopicFilterRequest.empty(), null, null, null).content()");
    }

    private static String generate(final String dataAccess) {

        final FrontendDirective directive
            = FrontendDirective.of(ROUTE, dataAccess, List.of(FrontendViewModel.HTMX), false, false);
        final EntityMetadata metadata = metadata();
        final FrontendViewModel view = FrontendViewModel
            .of(ROUTE, List.of(urgencyField(), topicsField()), FrontendDirective.CLIENT_ACCESS.equals(dataAccess),
                Set.of(FrontendViewModel.HTMX), false)
            .withFacets(List.of(new ListFacet(urgencyField(), ListFacet.Kind.ENUM, "urgencyIn", urgencyType()),
                new ListFacet(topicsField(), ListFacet.Kind.TO_MANY, "topicsIdIn", UUID_TYPE)));

        return new FrontendFilterAccessorGenerator(metadata, "proc.Name", new FrontendBinding(metadata, directive),
            view, surface(), ClassName.get(PACKAGE_NAME + ".frontend", ENTITY + "FrontendFilterAccessor")).generate()
            .toString();
    }

    private static QueryConfig surface() {

        final List<QueryableProperty> properties
            = List.of(new QueryableProperty(URGENCY, urgencyType(), true, IN), new QueryableProperty(TOPICS + ".id",
                UUID_TYPE, false, IN, QueryableProperty.ShapeKind.COLLECTION_ELEMENT));
        return new QueryConfig(PACKAGE_NAME, ENTITY, properties, List.of(), List.of(), true, false, false, Set.of(),
            Set.of(), false, false, false);
    }

    private static ClassName urgencyType() {

        return ClassName.get(PACKAGE_NAME, URGENCY_TYPE);
    }

    private static FrontendFieldModel urgencyField() {

        return new FrontendFieldModel(URGENCY, URGENCY_TYPE, urgencyType(), true, true, false,
            FieldSurface.of(new FieldListing(false, true), FieldConstraints.none()));
    }

    private static FrontendFieldModel topicsField() {

        return new FrontendFieldModel(TOPICS, "Topics", topicsType(), false, false, false,
            new FieldSurface(new FieldListing(false, true), FieldConstraints.none(),
                new FieldLink(FieldLink.LinkKind.TO_MANY, TOPIC, TOPICS), new FieldPresentation("", "name", "")));
    }

    private static ParameterizedTypeName topicsType() {

        return ParameterizedTypeName.get(ClassName.get(Set.class), ClassName.get(PACKAGE_NAME, TOPIC));
    }

    private static EntityMetadata metadata() {

        final PropertyDescriptor topics = new PropertyDescriptor(TOPICS, topicsType(), List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, TOPIC + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, TOPIC), ROUTE));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, ClassName.get(PACKAGE_NAME, ENTITY),
                ClassName.get(PACKAGE_NAME, ENTITY + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(topics), List.of())
            .api(CrudOperationSet.all(), "/bulletins")
            .persistence("bulletin", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
