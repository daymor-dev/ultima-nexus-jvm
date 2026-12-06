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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.UiFieldDeclaration;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

/**
 * The ticket entity, its team relationship and the team type the generated web forms are tested against.
 *
 * {@snippet :
 *
 * List<JavaFile> files = FrontendPickerFixtures.generate("SERVICE", FrontendPickerFixtures.filterableTeam(), true);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendPickerFixtures {

    /** The service-bound data access. */
    static final String SERVICE = "SERVICE";

    /** The client-bound data access. */
    static final String CLIENT = "CLIENT";

    /** The generated accessor. */
    static final String ACCESSOR = "TicketFrontendPickerAccessor";

    /** The htmx controller. */
    static final String CONTROLLER = "TicketHtmxController";

    /** The Vaadin form view. */
    static final String FORM_VIEW = "TicketFormView";

    /** The property labelling a team. */
    static final String NAME = "name";

    /** The type of a text property. */
    static final String TEXT = "java.lang.String";

    /** The annotation opting the related entity into filtering. */
    static final String QUERYABLE = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The annotation member opting an entity into filtering. */
    private static final String FILTERABLE = "filterable";

    /** A property a team may be filtered by instead of its name. */
    private static final String CODE = "code";

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.desk";

    /** The relationship's field name. */
    private static final String TEAM_FIELD = "team";

    /** The field shown with the relationship. */
    private static final String LOCATION_FIELD = "location";

    /** The entity's REST path. */
    private static final String REST_PATH = "tickets";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Ticket";

    /** The related entity's simple name. */
    private static final String TEAM_TYPE = "Team";

    /** The suffix of a generated entity type. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The related entity's identifier interface. */
    private static final String IDENTIFIABLE = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    private FrontendPickerFixtures() {

        // Not instantiable
    }

    static FakeSourceType filterableTeam() {

        return team(true).withAnnotation(FakeSourceAnnotation.of(QUERYABLE).with(FILTERABLE, true));
    }

    static FakeSourceType unfilterableTeam() {

        return team(true);
    }

    static FakeSourceType teamWithoutIdentifier() {

        return team(false).withAnnotation(FakeSourceAnnotation.of(QUERYABLE).with(FILTERABLE, true));
    }

    // A team that filters only by its code, not by the name that labels its rows.
    static FakeSourceType teamFilterableByCodeOnly() {

        return FakeSourceType
            .withProperties(PACKAGE_NAME + '.' + TEAM_TYPE, SourceShape.CONCRETE_CLASS,
                List.of(FakeSourceProperty.of(NAME, TEXT), FakeSourceProperty.of(CODE, TEXT)), List.of())
            .withAnnotation(FakeSourceAnnotation.of(QUERYABLE)
                .with(FILTERABLE, true)
                .with("fields",
                    FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.FilterableFields")
                        .with("include", List.of(CODE))))
            .withInterfaces(team(true).interfaces());
    }

    static String sourceOf(final List<JavaFile> files, final String simpleName) {

        return file(files, simpleName).toString();
    }

    static JavaFile file(final List<JavaFile> files, final String simpleName) {

        return files.stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName));
    }

    static MethodSpec method(final JavaFile file, final String name) {

        return file.typeSpec.methodSpecs.stream()
            .filter(method -> name.equals(method.name))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no method " + name));
    }

    static List<JavaFile> generate(final String dataAccess, final FakeSourceType team, final boolean withLocation) {

        final EntityMetadata metadata = metadata(dataAccess, withLocation);
        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder().withType(team).build();
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, "proc.Name", metadata.adapterPlan().frontendDirective(), Set.of())
            .searchedThrough(environment)
            .appendTo(sink);
        return sink;
    }

    private static FakeSourceType team(final boolean identifiable) {

        final FakeSourceType type = FakeSourceType.withProperties(PACKAGE_NAME + '.' + TEAM_TYPE,
            SourceShape.CONCRETE_CLASS, List.of(FakeSourceProperty.of(NAME, TEXT)), List.of());

        if (!identifiable) {

            return type;
        }
        return type.withInterfaces(List.of(
            new FakeSourceTypeRef(IDENTIFIABLE).withTypeArguments(List.of(new FakeSourceTypeRef("java.util.UUID")))));
    }

    private static EntityMetadata metadata(final String dataAccess, final boolean withLocation) {

        final Map<String, UiFieldDeclaration> declarations = new LinkedHashMap<>();
        declarations.put(TEAM_FIELD, new UiFieldDeclaration("", "", NAME));

        if (withLocation) {

            declarations.put(LOCATION_FIELD, new UiFieldDeclaration("", TEAM_FIELD, ""));
        }
        final FrontendDirective directive
            = FrontendDirective.of("", dataAccess, List.of("vaadin", "htmx"), false, false).withFields(declarations);
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final List<PropertyDescriptor> properties = new ArrayList<>();
        properties
            .add(new PropertyDescriptor("title", ClassName.get(String.class), List.of(), false, false, false, null));

        if (withLocation) {

            properties.add(new PropertyDescriptor(LOCATION_FIELD, ClassName.get(String.class), List.of(), false, false,
                false, null));
        }
        properties.add(
            new PropertyDescriptor(TEAM_FIELD, ClassName.get(PACKAGE_NAME, TEAM_TYPE), List.of(), false, false, false,
                RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                    ClassName.get(PACKAGE_NAME, TEAM_TYPE + ENTITY_SUFFIX), ClassName.get(PACKAGE_NAME, TEAM_TYPE),
                    REST_PATH)));
        final TypeName id = UUID_TYPE;

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + ENTITY_SUFFIX))
            .idTypeInfo(id, id)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), REST_PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .build();
    }
}
