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
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveKeysetAccessorEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveKeysetAccessorEmitterTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Account";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "AccountEntity";

    /** The request path the entity is exposed at. */
    private static final String PATH = "/accounts";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The related entity simple name. */
    private static final String OWNER_TYPE = "Owner";

    /** The String scalar type. */
    private static final ClassName STRING_TYPE = ClassName.get("java.lang", "String");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    @Test
    void shouldReadEachSortablePropertyThroughItsOwnAccessorWhenEmitted() {

        final String code = emit();

        assertThat(code).as("a cursor sorted on a column must carry THAT column's value")
            .contains("case \"reference\" -> model.getReference()")
            .contains("case \"balance\" -> model.getBalance()");
    }

    @Test
    void shouldFallBackToTheIdWhenPropertyIsNotSortable() {

        final String code = emit();

        assertThat(code).as("the id is every cursor's trailing tiebreaker").contains("default -> model.getId()");
    }

    @Test
    void shouldNotReturnTheIdForNamedPropertyWhenEmitted() {

        final String code = emit();

        // The base interface's default returns getId() for EVERY property. Inheriting it silently put the id
        // under the sort column's name, so the keyset predicate compared a UUID against a text column and the
        // cursor walk dropped or repeated rows at random.
        assertThat(code).as("no named case may resolve to the id")
            .doesNotContain("case \"reference\" -> model.getId()")
            .doesNotContain("case \"balance\" -> model.getId()");
    }

    @Test
    void shouldSkipRelationshipsWhenEmitted() {

        final String code = emit();

        assertThat(code).as("a keyset boundary must be a single comparable column, which a relationship is not")
            .doesNotContain("case \"owner\"");
    }

    private static String emit() {

        final TypeSpec.Builder builder = TypeSpec.classBuilder("AccountService");
        ReactiveKeysetAccessorEmitter.append(builder, metadata());
        return builder.build().toString();
    }

    private static EntityMetadata metadata() {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> scalars
            = List.of(new PropertyDescriptor("reference", STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor("balance", STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor("owner", ClassName.get(PACKAGE_NAME, OWNER_TYPE), List.of(), false, false, false,
                    RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE,
                        ClassName.get(PACKAGE_NAME, "OwnerEntity"), ClassName.get(PACKAGE_NAME, OWNER_TYPE), "")));
        final TypeName idType = UUID_TYPE;
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(idType, idType)
            .propertyCatalog(scalars, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("account", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
