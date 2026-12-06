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
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated GraphQL functional suite round-trips every
 * mutation input field exactly when a row can be written and read back.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlWriteAccessMethodsTest {

    /** Source package of the fixture entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the fixture entity. */
    private static final String ENTITY_NAME = "Shipment";

    /** The mixin a writable suite implements. */
    private static final String WRITE_SUITE = "FTGraphQlWriteTest";

    /** The mixin of the update round trip. */
    private static final String UPDATE_SUITE = "FTGraphQlUpdateTest";

    /** The UUID type both the key and a data field use. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** A data field typed as a UUID, published as a string. */
    private static final String TRACKING_ID = "trackingId";

    /** A data field typed as a date. */
    private static final String SHIPPED_ON = "shippedOn";

    @Test
    void shouldWriteEveryPublishedFieldWhenTheRowCanBeReadBack() {

        final String code = emit(fullScope(), typedFields());

        assertThat(code).contains(WRITE_SUITE).contains("List.of(\"trackingId\", \"shippedOn\")");
    }

    @Test
    void shouldCompareOnlyTextLikeFieldsExactly() {

        final String code = emit(fullScope(), typedFields());

        // A timestamp may render differently from how it was written, so it is only checked for being stored.
        assertThat(code).contains("Map.entry(\"trackingId\", \"00000000-0000-4000-8000-000000000001\")")
            .doesNotContain("Map.entry(\"shippedOn\"");
    }

    @Test
    void shouldMixInTheUpdateRoundTripWhenTheUpdateIsPublished() {

        final String code = emit(fullScope(), typedFields());

        assertThat(code).contains(UPDATE_SUITE).contains("return \"updateShipment\";");
    }

    @Test
    void shouldMixInNoUpdateRoundTripWhenTheUpdateIsNotPublished() {

        final GraphQlDirective noUpdate = new GraphQlDirective("",
            EnumSet.of(GraphQlOperation.FIND_BY_ID, GraphQlOperation.FIND_ALL, GraphQlOperation.SAVE), true);

        final String code = emit(noUpdate, typedFields());

        assertThat(code).contains(WRITE_SUITE).doesNotContain(UPDATE_SUITE).doesNotContain("updateShipment");
    }

    @Test
    void shouldWithholdTheSuiteWhenNoByIdReadIsPublished() {

        final GraphQlDirective noById
            = new GraphQlDirective("", EnumSet.of(GraphQlOperation.FIND_ALL, GraphQlOperation.SAVE), true);

        final String code = emit(noById, typedFields());

        assertThat(code).doesNotContain(WRITE_SUITE);
    }

    @Test
    void shouldWithholdTheSuiteWhenRequiredFieldHasNoSample() {

        final String code = emit(fullScope(), List.of(property("address", ClassName.get(PACKAGE_NAME, "Address"))));

        assertThat(code).doesNotContain(WRITE_SUITE);
    }

    private static GraphQlDirective fullScope() {

        return new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true);
    }

    private static List<PropertyDescriptor> typedFields() {

        return List.of(property(TRACKING_ID, UUID_TYPE), property(SHIPPED_ON, ClassName.get("java.time", "LocalDate")));
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static String emit(final GraphQlDirective directive, final List<PropertyDescriptor> properties) {

        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/shipments")
            .persistence("shipments", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(OutputAdapterKind.JPA),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null,
                null, directive))
            .build();

        return Objects
            .requireNonNull(EntityGraphQlFunctionalTestEmitter.emit(metadata, QueryConfig.disabled(), "test.Processor",
                GenerateTestsConfig.TestProfileConfig.defaults(), new SecurityRolesResolver.SecurityRoles(List.of(),
                    List.of(), List.of(), false, TenantResolverOption.HEADER)))
            .toString();
    }
}
