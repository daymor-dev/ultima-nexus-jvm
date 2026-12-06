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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.List;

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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FrontendOwnershipModel}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendOwnershipModelTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.memo";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Memo";

    /** The owning property. */
    private static final String OWNER = "owner";

    /** The ordinary text property. */
    private static final String TEXT = "text";

    /** The shared-write role. */
    private static final String ADMIN = "ADMIN";

    /** The text type. */
    private static final TypeName STRING_TYPE = ClassName.get(String.class);

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The form fields of the fixture view, owner last. */
    private static final List<FrontendFieldModel> FIELDS
        = List.of(FrontendFieldModel.of(TEXT, "Text", STRING_TYPE, false, true, true),
            FrontendFieldModel.of(OWNER, "Owner", STRING_TYPE, false, true, false));

    @Test
    void shouldTrackTheSubjectOfTextOwner() {

        final FrontendOwnershipModel model = FrontendOwnershipModel.of(owned(STRING_TYPE, true));

        assertThat(model.owned()).isTrue();
        assertThat(model.tracksSubject()).isTrue();
        assertThat(model.sharedRoles()).containsExactly(ADMIN);
    }

    @Test
    void shouldNotTrackTheSubjectOfNonTextOwner() {

        assertThat(FrontendOwnershipModel.of(owned(UUID_TYPE, true)).tracksSubject()).isFalse();
    }

    // The server grants a shared write to nobody when shared rows are unreadable, so the screens
    // must not offer one either -- "Everyone" would silently be stored as the viewer's own row.
    @Test
    void shouldGrantNoSharedWriteWhenSharedRowsAreUnreadable() {

        assertThat(FrontendOwnershipModel.of(owned(STRING_TYPE, false)).sharedRoles()).isEmpty();
    }

    @Test
    void shouldDropTheOwnerFromTheInputsButCarryItThroughWrites() {

        final FrontendOwnershipModel model = FrontendOwnershipModel.of(owned(STRING_TYPE, true));

        assertThat(model.inputFields(FIELDS)).extracting(FrontendFieldModel::name).containsExactly(TEXT);
        assertThat(model.carriedOwner(FIELDS)).extracting(FrontendFieldModel::name).isEqualTo(OWNER);
    }

    @Test
    void shouldLeaveTheFormUntouchedWhenTheEntityIsNotOwned() {

        final FrontendOwnershipModel model = FrontendOwnershipModel.of(metadata(PersistenceFlags.NONE, STRING_TYPE));

        assertThat(model.owned()).isFalse();
        assertThat(model.inputFields(FIELDS)).isEqualTo(FIELDS);
        assertThat(model.carriedOwner(FIELDS)).isNull();
    }

    private static EntityMetadata owned(final TypeName ownerType, final boolean sharedReadable) {

        return metadata(PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, OWNER, List.of(ADMIN), sharedReadable, "", "")), ownerType);
    }

    private static EntityMetadata metadata(final PersistenceFlags flags, final TypeName ownerType) {

        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor(TEXT, STRING_TYPE, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER, ownerType, List.of(), false, false, false, null));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "memos")
            .persistence("memo", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .build();
    }
}
