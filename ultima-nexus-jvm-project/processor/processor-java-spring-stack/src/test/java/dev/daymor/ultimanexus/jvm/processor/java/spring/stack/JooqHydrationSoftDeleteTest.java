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
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the target visibility the hydration of a generated jOOQ adapter gives the relationships it loads.
 *
 * <p>
 * Hydration reads the related rows straight from their tables, so a target that soft-deletes must have its trash left
 * out there exactly as its own listing leaves it out: a row pointing at a deleted target reads as pointing at nothing,
 * rather than exposing the data of a row that was deleted. A target that does not soft-delete is read unrestricted.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqHydrationSoftDeleteTest {

    /** Source package of the showcase entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the owning entity. */
    private static final String OWNER_NAME = "Account";

    /** Source simple name of the related entity. */
    private static final String TARGET_NAME = "Branch";

    /** Suffix of a generated entity's simple name. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The UUID id type both sides are keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The condition a soft-deleting target's rows must satisfy. */
    private static final String TARGET_VISIBLE = "Tables.BRANCH.DELETED.isFalse()";

    /** The to-one fetch of the related row. */
    private static final String TO_ONE_FETCH = "dsl.selectFrom(Tables.BRANCH).where(Tables.BRANCH.ID.eq(branchId)";

    @Test
    void shouldLeaveTheTrashOutOfToOneReferenceWhenTheTargetSoftDeletes() {

        final String code = hydrate(RelationshipDescriptor.Type.MANY_TO_ONE, true);

        assertThat(code).as("a deleted target is not attached to the row pointing at it")
            .contains(TO_ONE_FETCH + ".and(" + TARGET_VISIBLE + "))");
    }

    @Test
    void shouldReadEveryToOneTargetWhenItDoesNotSoftDelete() {

        final String code = hydrate(RelationshipDescriptor.Type.MANY_TO_ONE, false);

        assertThat(code).contains(TO_ONE_FETCH + ")").doesNotContain(TARGET_VISIBLE);
    }

    @Test
    void shouldLeaveTheTrashOutOfJoinTableFetchWhenTheTargetSoftDeletes() {

        final String code = hydrate(RelationshipDescriptor.Type.MANY_TO_MANY, true);

        assertThat(code).as("deleted targets are not attached through the join table")
            .contains(".where(Tables.ACCOUNT_BRANCH.ACCOUNT_ID.eq(entity.getId()).and(" + TARGET_VISIBLE + "))");
    }

    @Test
    void shouldReadEveryJoinedTargetWhenItDoesNotSoftDelete() {

        final String code = hydrate(RelationshipDescriptor.Type.MANY_TO_MANY, false);

        assertThat(code).contains(".where(Tables.ACCOUNT_BRANCH.ACCOUNT_ID.eq(entity.getId()))")
            .doesNotContain(TARGET_VISIBLE);
    }

    private static String hydrate(final RelationshipDescriptor.Type type, final boolean targetSoftDelete) {

        final ClassName target = ClassName.get(PACKAGE_NAME, TARGET_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(type, ClassName.get(PACKAGE_NAME, TARGET_NAME + ENTITY_SUFFIX), target),
            new RelationshipMapping(false, "", "", targetSoftDelete),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor("branch",
            ClassName.get(PACKAGE_NAME, TARGET_NAME + ENTITY_SUFFIX), List.of(), false, false, false, relationship));
        final EntityMetadata metadata = EntityMetadata.builder()
            .naming(PACKAGE_NAME, OWNER_NAME, ClassName.get(PACKAGE_NAME, OWNER_NAME),
                ClassName.get(PACKAGE_NAME, OWNER_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/accounts")
            .persistence("account", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
        final List<JavaFile> files = new JooqOutputAdapterGenerator(metadata, "test.Processor", true, true, false,
            BulkConfig.disabled(), "com.example.jooq").generate();

        return files.get(1).toString();
    }
}
