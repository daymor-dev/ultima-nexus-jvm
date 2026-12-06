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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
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
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the controller of an owned entity hands its on-the-fly projection the entity's read predicate.
 *
 * <p>
 * The projection queries the entity directly, past the service and the persistence adapter that narrow every other
 * read of an owned entity, so a controller that did not name the predicate would answer {@code ?fields=} with every
 * owner's rows.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OnTheFlyControllerSupportTest {

    /** The package the fixture entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The scalar owner property of the fixture entity. */
    private static final String OWNER = "owner";

    /** The fixture entity's simple name. */
    private static final String NOTE = "Note";

    /** The accessor the controller overrides to name the predicate. */
    private static final String ROW_SCOPE = "getOnTheFlyRowScope";

    @Test
    void shouldNameTheOwnershipPredicateInTheControllerOfAnOwnedEntity() {

        final String controller = accessors(metadata(ownership()));

        assertThat(controller)
            .contains("org.springframework.data.jpa.domain.Specification<com.example.NoteEntity> " + ROW_SCOPE + "(")
            .contains("return com.example.NoteOwnershipSpec.requireReadable();");
    }

    @Test
    void shouldLeaveTheControllerOfAnUnownedEntityUnnarrowed() {

        assertThat(accessors(metadata(OwnershipConfig.none()))).doesNotContain(ROW_SCOPE)
            .doesNotContain("OwnershipSpec");
    }

    private static String accessors(final EntityMetadata metadata) {

        final TypeSpec.Builder controller = TypeSpec.classBuilder("NoteController");

        OnTheFlyControllerSupport.addAccessors(controller, metadata, false);
        // JavaPoet wraps long qualified signatures; the assertions are about the tokens, not where it breaks.
        return controller.build().toString().replaceAll("\\s+", " ");
    }

    private static OwnershipConfig ownership() {

        return new OwnershipConfig(true, OWNER, List.of(), true, "", "");
    }

    private static EntityMetadata metadata(final OwnershipConfig ownership) {

        final ClassName string = ClassName.get(String.class);
        final ClassName uuid = ClassName.get("java.util", "UUID");

        return EntityMetadata.builder()
            .naming(PACKAGE, NOTE, ClassName.get(PACKAGE, NOTE), ClassName.get(PACKAGE, "NoteEntity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(new PropertyDescriptor("text", string, List.of(), false, false, false, null),
                new PropertyDescriptor(OWNER, string, List.of(), false, false, false, null)), List.of())
            .api(CrudOperationSet.all(), "/notes")
            .persistence("note", SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null))
            .build();
    }
}
