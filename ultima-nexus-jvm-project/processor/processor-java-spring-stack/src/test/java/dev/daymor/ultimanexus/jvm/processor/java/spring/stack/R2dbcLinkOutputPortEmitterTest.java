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
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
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
 * Unit tests for {@link R2dbcLinkOutputPortEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcLinkOutputPortEmitterTest {

    /** Source package of the showcase entities. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the owning entity. */
    private static final String OWNER_NAME = "Quote";

    /** Source simple name of the related entity. */
    private static final String TARGET_NAME = "Sector";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type both sides are keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** Suffix of a generated entity's simple name. */
    private static final String ENTITY_SUFFIX = "Entity";

    /** The clause making a repeated link a no-op. */
    private static final String ON_CONFLICT = "ON CONFLICT DO NOTHING";

    /** The owned target's quoted owner column. */
    private static final String OWNER_COLUMN = "\"owner\"";

    @Test
    void shouldUpsertTheJoinRowSoLinkingIsIdempotent() {

        final String code = emit(RelationshipCodegen.NONE);

        assertThat(code).as("a repeated PUT must not fail on the join table's primary key")
            .contains("INSERT INTO quote_sector (quote_id, sector_id) VALUES (:ownerId, :targetId) " + ON_CONFLICT);
        assertThat(code).as("the port is the reactive one, and the statement runs on the reactive client")
            .contains("implements ReactiveOutputPortLink<QuoteEntity, SectorEntity, QuoteSectorEntity, QuoteSectorId>")
            .contains("template.getDatabaseClient()");
    }

    @Test
    void shouldWriteTheJoinTableDirectlyForDeleteAndExists() {

        final String code = emit(RelationshipCodegen.NONE);

        assertThat(code).as("a join table belongs to neither aggregate, so the port composes its own SQL")
            .contains("DELETE FROM quote_sector WHERE quote_id = :ownerId AND sector_id = :targetId")
            .contains("SELECT EXISTS (SELECT 1 FROM quote_sector WHERE quote_id = :ownerId AND sector_id = :targetId)");
    }

    @Test
    void shouldOmitTheReadSideWhenNoReadFeatureIsDeclared() {

        final String code = emit(RelationshipCodegen.NONE);

        assertThat(code).as("a link-only relationship needs no query executor").doesNotContain("R2dbcQueryExecutor");
    }

    @Test
    void shouldCorrelateThroughTheJoinTableWhenFindIsDeclared() {

        final String code = emit(new RelationshipCodegen(true, true, false, true, false, false, false));

        assertThat(code).as("the related page is read by the entity's own executor, narrowed to the linked ids")
            .contains("SELECT sector_id FROM quote_sector WHERE quote_id = :ownerId")
            .contains("findAllMatching")
            .contains("countMatching");
    }

    @Test
    void shouldNarrowTheLinkedRowsOfAnOwnedTargetToTheCallersScope() {

        final String code = emit(new RelationshipCodegen(true, true, false, true, false, false, false),
            new TargetAccess(TARGET_NAME, OWNER_COLUMN, "", List.of("LISTENER"), false));

        // Another subject's sector is neither listed, counted, nor linkable: the target's own owner column
        // narrows every read, and a write is gated on the target being in scope.
        assertThat(code).contains("implements ReactiveOutputPortLinkOwned<")
            .contains("Criteria.where(\"id\").in(ids).and(ownership.scoped(")
            .contains("ownership.scoped(\"Sector\", \"\\\"owner\\\"\", \"\", scope)")
            .contains("targetInScope(final OwnershipScope scope,");
    }

    @Test
    void shouldLeaveTheTrashOutOfTheLinkedPageWhenTheTargetSoftDeletes() {

        final String code
            = emit(new RelationshipCodegen(true, true, false, true, false, false, false), TargetAccess.NONE, true);

        assertThat(code).as("the executor reading the target table is confined to its visible rows")
            .contains("new R2dbcQueryExecutor<>(template, SectorEntity.class, R2dbcSoftDelete.visible())");
    }

    @Test
    void shouldReadEveryLinkedRowWhenTheTargetDoesNotSoftDelete() {

        final String code = emit(new RelationshipCodegen(true, true, false, true, false, false, false));

        assertThat(code).contains("new R2dbcQueryExecutor<>(template, SectorEntity.class)")
            .doesNotContain("R2dbcSoftDelete");
    }

    @Test
    void shouldAnswerPairsOfAnotherTenantAsAbsentWhenBothSidesAreTenantScoped() {

        final String code = emitTenantScoped(true, true);

        assertThat(code).as("the port reads through the template confined to the pipeline's tenant")
            .contains("final R2dbcEntityTemplate entityTemplate")
            .contains("this.template = R2dbcTenancy.rowLevel(tenantContext).confine(entityTemplate);")
            .contains("private final R2dbcEntityOperations template;");
        assertThat(code).as("a pair is held only when both its rows are the caller's tenant's")
            .contains("private Mono<Void> requireHeld(final Object ownerId, final Object targetId)")
            .contains("template.exists(Query.query(Criteria.where(\"id\").is(ownerId)), QuoteEntity.class)")
            .contains("template.exists(Query.query(Criteria.where(\"id\").is(targetId)), SectorEntity.class)")
            .contains("new NotFoundException(\"Quote\", ownerId)")
            .contains("new NotFoundException(\"Sector\", targetId)");
        assertThat(code).as("a link to another tenant's row is refused before the join row is written")
            .contains("requireHeld(key.getQuoteId(), key.getSectorId()).then(Mono.defer(() -> template")
            .contains(ON_CONFLICT);
        assertThat(code).as("an existence probe, a delete and a linked page ask the same question first")
            .contains("requireHeld(quoteId, null).thenMany(Flux.defer(")
            .contains("requireHeld(quoteId, null).then(Mono.defer(");
    }

    @Test
    void shouldReadOnlyTheTenantsOwnersWhenTheOwnerIsTenantScopedAndInverseReadsAreDeclared() {

        final String code = emit(new RelationshipCodegen(true, true, false, true, false, false, false),
            TargetAccess.NONE.withTenantScoped(true), false, true, new InverseReads("quotes", true, true));

        assertThat(code).as("the join table names every tenant's owners, so the ids are read back through the template")
            .contains("template.select(QuoteEntity.class)")
            .contains(".matching(Query.query(Criteria.where(\"id\").in(ids)).columns(\"id\"))")
            .contains("requireHeld(null, targetId)");
    }

    @Test
    void shouldReadPairsUnconfinedWhenNeitherSideIsTenantScoped() {

        assertThat(emitTenantScoped(false, false)).doesNotContain("TenantContext")
            .doesNotContain("requireHeld")
            .contains("this.template = template;");
    }

    private static String emitTenantScoped(final boolean ownerScoped, final boolean targetScoped) {

        final RelationshipCodegen codegen = new RelationshipCodegen(true, true, true, true, true, true, true);

        return emit(codegen, TargetAccess.NONE.withTenantScoped(targetScoped), false, ownerScoped, InverseReads.NONE);
    }

    private static String emit(final RelationshipCodegen codegen) {

        return emit(codegen, TargetAccess.NONE);
    }

    private static String emit(final RelationshipCodegen codegen, final TargetAccess access) {

        return emit(codegen, access, false);
    }

    private static
        String emit(final RelationshipCodegen codegen, final TargetAccess access, final boolean targetSoftDelete) {

        return emit(codegen, access, targetSoftDelete, false, InverseReads.NONE);
    }

    private static String emit(
        final RelationshipCodegen codegen, final TargetAccess access, final boolean targetSoftDelete,
        final boolean ownerTenantScoped, final InverseReads inverse) {

        final ClassName target = ClassName.get(PACKAGE_NAME, TARGET_NAME);
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_MANY,
                ClassName.get(PACKAGE_NAME, TARGET_NAME + ENTITY_SUFFIX), target),
            new RelationshipMapping(false, "", "", targetSoftDelete),
            new RelationshipPersistence(false, List.of(), "", false), codegen, access).withInverseReads(inverse);
        final LinkStackContext context = new LinkStackContext(metadata(relationship, ownerTenantScoped), relationship,
            ClassName.get(PACKAGE_NAME, "QuoteSectorRepository"), ClassName.get(PACKAGE_NAME, "QuoteSectorEntity"),
            ClassName.get(PACKAGE_NAME, "QuoteSectorId"), ClassName.get(PACKAGE_NAME, "SectorRepository"),
            PROCESSOR_NAME);
        return new R2dbcLinkOutputPortEmitter().emit(context, ClassName.get(PACKAGE_NAME, "QuoteSectorOutputPort"))
            .toString();
    }

    private static EntityMetadata metadata(final RelationshipDescriptor relationship, final boolean tenantScoped) {

        final PersistenceFlags flags;

        if (tenantScoped) {

            flags = new PersistenceFlags(false, false, false, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL),
                OwnershipConfig.none());
        } else {

            flags = PersistenceFlags.NONE;
        }

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor("sectors", target(), List.of(), false, false, false, relationship));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, OWNER_NAME, ClassName.get(PACKAGE_NAME, OWNER_NAME),
                ClassName.get(PACKAGE_NAME, OWNER_NAME + ENTITY_SUFFIX))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/quotes")
            .persistence("quote", SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    private static ClassName target() {

        return ClassName.get(PACKAGE_NAME, TARGET_NAME);
    }
}
