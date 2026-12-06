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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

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
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OwnershipTestPlan} — how a generated suite has to
 * authenticate to see the rows it wrote.
 *
 * <p>
 * The failure these guard against is silent in both directions. A plan that
 * wrongly applies makes the suite post a subject string into a column that is not
 * the owner; a plan that wrongly does not apply leaves the row written by one
 * identity and read back by another, which a correct narrowing answers with an
 * empty page — the same answer a broken narrowing gives. So the absent cases are
 * pinned as tightly as the applying one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipTestPlanTest {

    /** The package the fixture entity is declared in. */
    private static final String PACKAGE_NAME = "com.example";

    /** The fixture entity's simple name, which is also the table it maps to. */
    private static final String ENTITY_NAME = "Note";

    /** The REST path the fixture is served under. */
    private static final String PATH = "notes";

    /** The scalar property the fixture declares its owner on. */
    private static final String OWNER_FIELD = "owner";

    /** A property that is not the owner, doubling as the table name. */
    private static final String OTHER_FIELD = "note";

    /** The relationship owner's target entity. */
    private static final String ACCOUNT_ENTITY = "Account";

    /** The property a relationship owner is declared on. */
    private static final String ACCOUNT_FIELD = "account";

    private static PropertyDescriptor scalar(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static PropertyDescriptor relationship(final String name) {

        final ClassName account = ClassName.get(PACKAGE_NAME, ACCOUNT_ENTITY);
        return new PropertyDescriptor(name, account, List.of(), false, false, false,
            RelationshipDescriptor.simple(RelationshipDescriptor.Type.MANY_TO_ONE, account, account, ""));
    }

    private static
        EntityMetadata metadataWith(final OwnershipConfig ownership, final List<PropertyDescriptor> properties) {

        return metadataWith(ownership, properties, false);
    }

    // seededOverHttp() is true exactly for an R2DBC store, which a suite cannot write to directly.
    private static EntityMetadata metadataWith(
        final OwnershipConfig ownership, final List<PropertyDescriptor> properties, final boolean seedsOverHttp) {

        final AdapterPlan plan;

        if (seedsOverHttp) {

            plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));
        } else {

            plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));
        }
        final TypeName idType = TypeName.get(UUID.class);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME))
            .idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(OTHER_FIELD, SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }

    @Test
    void shouldAuthenticateAsTheOwnerWhenTheOwnerColumnIsTextual() {

        final OwnershipTestPlan plan = OwnershipTestPlan.resolve(metadataWith(
            new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", ""),
            List.of(scalar(OTHER_FIELD, TypeName.get(String.class)), scalar(OWNER_FIELD, TypeName.get(String.class)))));

        assertThat(plan.applies()).isTrue();
        assertThat(plan.ownerFieldName()).isEqualTo(OWNER_FIELD);
        assertThat(plan.subject()).isEqualTo(OwnershipTestPlan.OWNER_SUBJECT);
    }

    // The seeded value and the minted subject are the same string by construction -- two constants
    // that drifted apart would write a row under one identity and read it back under another.
    @Test
    void shouldSeedTheOwnerWithTheSubjectItAuthenticatesAs() {

        final OwnershipTestPlan plan = OwnershipTestPlan
            .resolve(metadataWith(new OwnershipConfig(true, OWNER_FIELD, List.of("ADMIN"), true, "", ""),
                List.of(scalar(OWNER_FIELD, TypeName.get(String.class)))));

        assertThat(plan.ownsField(OWNER_FIELD)).isTrue();
        assertThat(plan.ownsField(OTHER_FIELD)).isFalse();
    }

    // Who stamps the owner depends on how the suite seeds. Over HTTP the server does it from the
    // caller's scope, and a builder naming somebody else would be refused -- which is what broke every
    // cross-entity link seed until the builder stopped stamping on that path.
    @Test
    void shouldLeaveTheOwnerToTheServerWhenTheSuiteSeedsOverHttp() {

        final EntityMetadata metadata = metadataWith(new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", ""),
            List.of(scalar(OWNER_FIELD, TypeName.get(String.class))), true);

        assertThat(OwnershipTestPlan.resolve(metadata).seededOwner()).isNull();
    }

    // Seeding through the repository skips the request entirely, so nothing else can supply the owner
    // and an unstamped row belongs to nobody the suite can authenticate as.
    @Test
    void shouldStampTheOwnerWhenTheSuiteSeedsThroughTheRepository() {

        final EntityMetadata metadata = metadataWith(new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", ""),
            List.of(scalar(OWNER_FIELD, TypeName.get(String.class))), false);

        assertThat(OwnershipTestPlan.resolve(metadata).seededOwner())
            .hasToString('"' + OwnershipTestPlan.OWNER_SUBJECT + '"');
    }

    @Test
    void shouldNotApplyWhenTheEntityDeclaresNoOwnership() {

        final OwnershipTestPlan plan = OwnershipTestPlan
            .resolve(metadataWith(OwnershipConfig.none(), List.of(scalar(OTHER_FIELD, TypeName.get(String.class)))));

        assertThat(plan.applies()).isFalse();
        assertThat(plan.ownsField(OWNER_FIELD)).isFalse();
    }

    // A foreign key holds another row's generated id, which the suite does not know when it builds
    // the body -- seeding a subject string there would post a reference to a row that does not exist.
    @Test
    void shouldNotApplyWhenTheOwnerIsAnUnrelatableRelationship() {

        final OwnershipTestPlan plan
            = OwnershipTestPlan.resolve(metadataWith(new OwnershipConfig(true, ACCOUNT_FIELD, List.of(), true, "", ""),
                List.of(relationship(ACCOUNT_FIELD))));

        assertThat(plan.applies()).isFalse();
    }

    // A dotted path is refused on the same ground and one more: the segment past the relationship
    // names a column on the related table, so nothing on this body reaches it.
    @Test
    void shouldNotApplyWhenTheOwnerPathReachesThroughTheRelationship() {

        final OwnershipTestPlan plan = OwnershipTestPlan
            .resolve(metadataWith(new OwnershipConfig(true, ACCOUNT_FIELD + ".id", List.of(), true, "", ""),
                List.of(relationship(ACCOUNT_FIELD))));

        assertThat(plan.applies()).isFalse();
    }

    // A non-string owner column (a UUID, a numeric account key) is a value the suite cannot invent
    // and have mean anything, so the plan declines rather than sampling one.
    @Test
    void shouldNotApplyWhenTheOwnerColumnIsNotTextual() {

        final OwnershipTestPlan plan
            = OwnershipTestPlan.resolve(metadataWith(new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", ""),
                List.of(scalar(OWNER_FIELD, TypeName.get(UUID.class)))));

        assertThat(plan.applies()).isFalse();
    }

    // The declared owner naming no property at all is a wiring defect the plan must not paper over
    // by seeding a field that does not exist.
    @Test
    void shouldNotApplyWhenTheDeclaredOwnerNamesNoProperty() {

        final OwnershipTestPlan plan
            = OwnershipTestPlan.resolve(metadataWith(new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", ""),
                List.of(scalar(OTHER_FIELD, TypeName.get(String.class)))));

        assertThat(plan.applies()).isFalse();
    }
}
