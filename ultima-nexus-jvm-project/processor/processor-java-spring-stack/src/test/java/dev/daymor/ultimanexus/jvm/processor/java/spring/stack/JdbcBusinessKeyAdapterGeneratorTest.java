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

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the business-key lookup {@link JdbcOutputAdapterGenerator} emits for an entity declaring
 * {@code @BusinessKey}.
 *
 * <p>
 * The lookup is the by-id read with the key as its predicate, so the cases pin that it is joined to every restriction
 * the by-id read honours: the owner scope of an owned entity, the visibility of a soft-deleting one, and the tenant
 * confinement of the template it reads through.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JdbcBusinessKeyAdapterGeneratorTest {

    /** The signature of the lookup. */
    private static final String LOOKUP = "findByBusinessKey(final String businessKey)";

    /** The signature of the lookup of a compound key. */
    private static final String COMPOUND_LOOKUP = "findByBusinessKey(final Map<String, Object> businessKey)";

    /** The port a keyed entity's adapter fulfils. */
    private static final String PORT = "OutputPortFindByBusinessKey<String, AccountEntity>";

    /** The first key property. */
    private static final String REFERENCE = "reference";

    /** The second key property of the compound key, which is also the owner. */
    private static final String OWNER = "owner";

    /** The package of the entity. */
    private static final String EXAMPLE = "com.example";

    /** The type of every key property. */
    private static final ClassName STRING = ClassName.get(String.class);

    /** The body of the lookup of an unowned entity. */
    private static final String FIND = "return businessKeyLookup.find(businessKey);";

    /** The separator and opening quote before the first key property. */
    private static final String PROPERTIES = ", \"";

    /** The closing quote and the separator before the next key property. */
    private static final String QUOTED_NEXT = "\", \"";

    /** The closing quote and the end of the construction. */
    private static final String CLOSE = "\");";

    /** The runtime lookup's construction up to the key properties. */
    private static final String LOOKUP_NEW
        = "this.businessKeyLookup = new JdbcBusinessKeyLookup<>(template, AccountEntity.class, ";

    /** The one-property key. */
    private static final BusinessKeyField SINGLE
        = BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, STRING)));

    /** The compound key. */
    private static final BusinessKeyField COMPOUND = BusinessKeyField
        .of(List.of(new BusinessKeyField.Component(REFERENCE, STRING), new BusinessKeyField.Component(OWNER, STRING)));

    @Test
    void shouldFulfilTheLookupPortAndReadTheKeyThroughTheRuntimeLookup() {

        final String[] files = generate(keyed(PersistenceFlags.NONE, SINGLE, DtoTypology.SAME));

        assertThat(files[0]).as("the composed port").contains(PORT);
        assertThat(files[1]).contains("private final JdbcBusinessKeyLookup<AccountEntity> businessKeyLookup;")
            .contains(LOOKUP_NEW + "Criteria.empty()" + PROPERTIES + REFERENCE + CLOSE);
        assertThat(bodyOf(files[1], LOOKUP)).contains(FIND).doesNotContain("ownedRows");
    }

    @Test
    void shouldLookUpAmongTheRowsTheCallerMayReadWhenOwned() {

        final String code = generate(keyed(ownedFlags(), SINGLE, DtoTypology.SAME))[1];

        assertThat(bodyOf(code, LOOKUP)).as("the key is joined to the read scope, exactly as the by-id read")
            .contains("businessKeyLookup.find(businessKey, ownedRows.restriction(ownership.readScope()))");
    }

    @Test
    void shouldLookUpOnlyVisibleRowsWhenSoftDeleting() {

        final String code = generate(keyed(PersistenceFlags.of(false, false, true), SINGLE, DtoTypology.SAME))[1];

        assertThat(code).contains(LOOKUP_NEW + "JdbcSoftDelete.visible()" + PROPERTIES + REFERENCE + CLOSE);
    }

    @Test
    void shouldReadThroughTheTenantConfinedTemplateWhenTenantScoped() {

        final String code = generate(keyed(new PersistenceFlags(false, false, false,
            TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), OwnershipConfig.none()), SINGLE, DtoTypology.SAME))[1];

        assertThat(code.indexOf("this.template = this.tenancy.confine(")).as("the template is confined first")
            .isNotNegative()
            .isLessThan(code.indexOf("this.businessKeyLookup = new JdbcBusinessKeyLookup<>(template"));
    }

    @Test
    void shouldPassEveryPropertyOfCompoundKeyAsMap() {

        final String code = generate(keyed(PersistenceFlags.NONE, COMPOUND, DtoTypology.SAME))[1];

        assertThat(code).contains(PROPERTIES + REFERENCE + QUOTED_NEXT + OWNER + CLOSE);
        assertThat(bodyOf(code, COMPOUND_LOOKUP)).contains(FIND);
    }

    @Test
    void shouldMapTheRowToTheDomainModelWhenTheEntityIsMapped() {

        final String code = generate(keyed(PersistenceFlags.NONE, SINGLE, mappedTypology()))[1];

        assertThat(bodyOf(code, LOOKUP)).contains(".map(entityMapper::toDomain)");
    }

    @Test
    void shouldEmitNoLookupWhenTheEntityDeclaresNoBusinessKey() {

        final String[] files = generate(keyed(PersistenceFlags.NONE, BusinessKeyField.NONE, DtoTypology.SAME));

        assertThat(files[0]).doesNotContain("FindByBusinessKey");
        assertThat(files[1]).doesNotContain("BusinessKey");
    }

    private static PersistenceFlags ownedFlags() {

        return PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, OWNER, List.of(), true, "", ""));
    }

    private static DtoTypology mappedTypology() {

        return DtoTypology.single(ClassName.get(EXAMPLE, "AccountDto"), ClassName.get(EXAMPLE, "Account"),
            ClassName.get(EXAMPLE, "AccountDtoMapper"), ClassName.get(EXAMPLE, "AccountEntityMapper"));
    }

    private static
        EntityMetadata keyed(final PersistenceFlags flags, final BusinessKeyField key, final DtoTypology typology) {

        return SoftDeleteAdapterFixtures.keyed(OutputAdapterKind.JDBC, flags, key, typology);
    }

    private static String[] generate(final EntityMetadata metadata) {

        return new JdbcOutputAdapterGenerator(metadata, SoftDeleteAdapterFixtures.PROCESSOR_NAME, true, true, true,
            BulkConfig.disabled()).generate().stream().map(JavaFile::toString).toArray(String[]::new);
    }

    private static String bodyOf(final String code, final String signature) {

        final int start = code.indexOf(signature);

        assertThat(start).as("the generated source declares " + signature).isNotNegative();

        final int end = code.indexOf("\n    }\n", start);
        return code.substring(start, end);
    }
}
