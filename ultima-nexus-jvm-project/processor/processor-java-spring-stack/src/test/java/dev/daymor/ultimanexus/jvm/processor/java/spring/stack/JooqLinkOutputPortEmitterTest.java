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
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.LinkStackContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the target visibility {@link JooqLinkOutputPortEmitter} gives the linked page of a many-to-many
 * relationship.
 *
 * <p>
 * The linked page reads the target's own table, so a target that soft-deletes must have its trash left out of the
 * page and the count exactly as its own listing leaves it out; a target that does not is read unconfined.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqLinkOutputPortEmitterTest {

    /** Source package of the showcase entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the owning entity. */
    private static final String OWNER_NAME = "Quote";

    /** Source simple name of the related entity. */
    private static final String TARGET_NAME = "Sector";

    /** Suffix of a generated entity's simple name. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The UUID id type both sides are keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The target-entity construction the read side's executor is created with. */
    private static final String EXECUTOR_START = "this.queryExecutor = new JooqQueryExecutor<>(";

    /** The call a tenant-confined port makes to decide whether a pair is the caller's tenant's. */
    private static final String HELD = "held(";

    @Test
    void shouldLeaveTheTrashOutOfTheLinkedPageWhenTheTargetSoftDeletes() {

        final String code = emit(true);

        assertThat(code).as("the executor reading the target table is confined to its visible rows")
            .contains(EXECUTOR_START)
            .contains("SectorEntity.class, Tables.SECTOR.DELETED.isFalse())");
    }

    @Test
    void shouldReadEveryLinkedRowWhenTheTargetDoesNotSoftDelete() {

        final String code = emit(false);

        assertThat(code).as("a plain target is read unrestricted")
            .contains(EXECUTOR_START)
            .contains("Tables.SECTOR, SectorEntity.class)")
            .doesNotContain("DELETED");
    }

    @Test
    void shouldAnswerPairsOfAnotherTenantAsAbsentWhenBothSidesAreTenantScoped() {

        final String code = emit(false, true);

        assertThat(code).as("the related page is confined to the caller's tenant's targets")
            .contains(".confinedTo(this.tenancy, Tables.SECTOR.TENANT_ID)");
        assertThat(code).as("a link naming a row of another tenant is refused as a missing one")
            .contains("if (!held(key.getQuoteId(), key.getSectorId())) {")
            .contains("this.tenancy.condition(Tables.QUOTE.TENANT_ID)")
            .contains("this.tenancy.condition(Tables.SECTOR.TENANT_ID)");
        assertThat(code).as("an existence probe of another tenant's pair answers absent")
            .contains("return held(key.getQuoteId(), key.getSectorId()) && dsl.fetchExists(");
        assertThat(code).as("only the pairs of an owner of the caller's tenant are read")
            .contains(".and(Tables.QUOTE_SECTOR.QUOTE_ID.in(dsl.select(Tables.QUOTE.ID).from(Tables.QUOTE)"
                + ".where(this.tenancy.condition(Tables.QUOTE.TENANT_ID))))");
    }

    @Test
    void shouldGuardStatementsWithoutPredicateWhenOwnerIsSchemaIsolated() {

        final String code = emit(false, true, TenantStrategyKind.SCHEMA);

        assertThat(code).as("the port's statements run through a context refusing a connection with no tenant")
            .contains("final DSLContext dsl = JooqTenancy.schema(tenantContext).confine(injectedDsl);")
            .doesNotContain("TENANT_ID")
            .doesNotContain(HELD);
    }

    @Test
    void shouldReadPairsUnconfinedWhenNeitherSideIsTenantScoped() {

        assertThat(emit(false)).doesNotContain("TenantContext").doesNotContain(HELD);
    }

    private static String emit(final boolean targetSoftDelete) {

        return emit(targetSoftDelete, false);
    }

    private static String emit(final boolean targetSoftDelete, final boolean tenantScoped) {

        return emit(targetSoftDelete, tenantScoped, TenantStrategyKind.ROW_LEVEL);
    }

    private static
        String emit(final boolean targetSoftDelete, final boolean tenantScoped, final TenantStrategyKind strategy) {

        final ClassName target = ClassName.get(PACKAGE_NAME, TARGET_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, TARGET_NAME + ENTITY_SUFFIX), target),
            new RelationshipMapping(false, "", "", targetSoftDelete),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(true, true, false, true, false, false, false),
            TargetAccess.NONE.withTenantScoped(tenantScoped && strategy == TenantStrategyKind.ROW_LEVEL));
        final LinkStackContext context = new LinkStackContext(metadata(relationship, tenantScoped, strategy),
            relationship, ClassName.get(PACKAGE_NAME, "QuoteSectorRepository"),
            ClassName.get(PACKAGE_NAME, "QuoteSectorEntity"), ClassName.get(PACKAGE_NAME, "QuoteSectorId"),
            ClassName.get(PACKAGE_NAME, "SectorRepository"), "test.Processor");

        return new JooqLinkOutputPortEmitter("com.example.jooq")
            .emit(context, ClassName.get(PACKAGE_NAME, "QuoteSectorOutputPort"))
            .toString();
    }

    private static EntityMetadata metadata(
        final RelationshipDescriptor relationship, final boolean tenantScoped, final TenantStrategyKind strategy) {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JOOQ),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> properties = List.of(new PropertyDescriptor("sectors",
            ClassName.get(PACKAGE_NAME, TARGET_NAME), List.of(), false, false, false, relationship));

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, OWNER_NAME, ClassName.get(PACKAGE_NAME, OWNER_NAME),
                ClassName.get(PACKAGE_NAME, OWNER_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/quotes")
            .persistence("quote", SourceKind.RECORD, flags(tenantScoped, strategy),
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static PersistenceFlags flags(final boolean tenantScoped, final TenantStrategyKind strategy) {

        if (!tenantScoped) {

            return PersistenceFlags.NONE;
        }
        return new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none());
    }
}
