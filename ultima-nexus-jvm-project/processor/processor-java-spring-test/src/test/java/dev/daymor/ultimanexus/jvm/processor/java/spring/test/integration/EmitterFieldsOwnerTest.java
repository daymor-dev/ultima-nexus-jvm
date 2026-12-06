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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the field a generated suite mutates, filters on or projects is never the row's owner.
 *
 * <p>
 * The owner is decided by the server from the caller. A suite that patched it to a sampled value would be
 * refused, and one filtering on it could not tell its rows apart, since every seeded row carries the same
 * owner. An entity whose only string is the owner therefore has no such field, and those tests are not
 * generated for it.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EmitterFieldsOwnerTest {

    /** The package the fixture entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The fixture entity's simple name. */
    private static final String ENTITY = "Follow";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** A string property that is not the owner. */
    private static final String NAME = "name";

    @Test
    void shouldNotPickTheOwnerAsTheFieldToMutateWhenItIsTheOnlyString() {

        final EntityMetadata metadata = owned(List.of(string(OWNER)));

        assertThat(EmitterFields.firstMutableStringField(metadata)).isNull();
        assertThat(EmitterFields.firstPlainStringField(metadata)).isNull();
    }

    @Test
    void shouldPickTheFirstStringThatIsNotTheOwner() {

        final EntityMetadata metadata = owned(List.of(string(OWNER), string(NAME)));

        assertThat(EmitterFields.firstMutableStringField(metadata)).isEqualTo(NAME);
        assertThat(EmitterFields.firstPlainStringField(metadata)).isEqualTo(NAME);
    }

    @Test
    void shouldStillPickStringNamedLikeTheOwnerWhenTheEntityIsNotOwned() {

        final EntityMetadata metadata = build(OwnershipConfig.none(), List.of(string(OWNER)));

        assertThat(EmitterFields.firstMutableStringField(metadata)).isEqualTo(OWNER);
    }

    private static EntityMetadata owned(final List<PropertyDescriptor> properties) {

        return build(new OwnershipConfig(true, OWNER, List.of(), true, "", ""), properties);
    }

    private static PropertyDescriptor string(final String name) {

        return new PropertyDescriptor(name, ClassName.get(String.class), List.of(), false, false, false, null);
    }

    private static EntityMetadata build(final OwnershipConfig ownership, final List<PropertyDescriptor> properties) {

        final TypeName idType = TypeName.get(UUID.class);

        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY))
            .idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "follows")
            .persistence("follow", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
