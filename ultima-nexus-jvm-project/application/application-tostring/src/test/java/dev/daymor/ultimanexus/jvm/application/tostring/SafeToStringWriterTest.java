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

package dev.daymor.ultimanexus.jvm.application.tostring;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pins {@link SafeToStringWriter} field rendering: the writer
 * matches the canonical record visual shape, honours
 * {@code @Masked} via {@link MaskStrategy}, summarises
 * collections by size only, and renders relationships by id to
 * avoid bidirectional cycles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SafeToStringWriterTest {

    /** Reusable simple type name. */
    private static final String EMPLOYEE = "Employee";

    /** Reusable field name used across multiple rendering cases. */
    private static final String NAME_FIELD = "name";

    /** Reusable field name for the masked password cases. */
    private static final String PASSWORD_FIELD = "password";

    /** Reusable field name for collection cases. */
    private static final String ROLES_FIELD = "roles";

    /** Reusable field name for relationship cases. */
    private static final String COMPANY_FIELD = "company";

    /** Reusable role value. */
    private static final String USER_ROLE = "USER";

    /** Id literal used to assemble expected strings. */
    private static final String COMPANY_ID_TEXT = "00000000-0000-0000-0000-000000000001";

    /** Reusable id for relationship tests. */
    private static final UUID COMPANY_ID = UUID.fromString(COMPANY_ID_TEXT);

    /** Reusable company display name. */
    private static final String COMPANY_NAME = "Acme";

    /** Composite-case numeric id. */
    private static final int COMPOSITE_ID = 42;

    /** Sample card number used in the LAST_FOUR mask case. */
    private static final String CARD_NUMBER = "4242424242424242";

    @Test
    void shouldRenderEmptyShapeWhenNoFieldsAppended() {

        assertThat(SafeToStringWriter.of(EMPLOYEE).build()).isEqualTo("Employee()");
    }

    @Test
    void shouldRenderSingleFieldWithoutSeparator() {

        assertThat(SafeToStringWriter.of(EMPLOYEE).field(NAME_FIELD, "Ada").build()).isEqualTo("Employee(name=Ada)");
    }

    @Test
    void shouldRenderMultipleFieldsCommaSeparated() {

        final String rendered = SafeToStringWriter.of(EMPLOYEE).field("id", 1).field(NAME_FIELD, "Ada").build();

        assertThat(rendered).isEqualTo("Employee(id=1, name=Ada)");
    }

    @Test
    void shouldRenderNullValueAsNullLiteral() {

        assertThat(SafeToStringWriter.of(EMPLOYEE).field(NAME_FIELD, null).build()).isEqualTo("Employee(name=null)");
    }

    @Test
    void shouldMaskValueViaStrategyOnMaskedField() {

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).maskedField(PASSWORD_FIELD, "supersecret", MaskStrategy.FULL).build();

        assertThat(rendered).isEqualTo("Employee(password=***)");
    }

    @Test
    void shouldRespectMaskStrategyReturningPartial() {

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).maskedField("card", CARD_NUMBER, MaskStrategy.LAST_FOUR).build();

        assertThat(rendered).isEqualTo("Employee(card=***4242)");
    }

    @Test
    void shouldRenderNullMaskedFieldAsNullWithoutCallingFunction() {

        final String rendered = SafeToStringWriter.of(EMPLOYEE).maskedField(PASSWORD_FIELD, null, value -> {

            throw new AssertionError("function must not be called on null");
        }).build();

        assertThat(rendered).isEqualTo("Employee(password=null)");
    }

    @Test
    void shouldRejectNullMaskFunction() {

        assertThatThrownBy(() -> SafeToStringWriter.of(EMPLOYEE).maskedField(PASSWORD_FIELD, "x", null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldSummariseCollectionBySize() {

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).collectionField(ROLES_FIELD, List.of(USER_ROLE, "ADMIN")).build();

        assertThat(rendered).isEqualTo("Employee(roles=[size=2])");
    }

    @Test
    void shouldSummariseNullCollectionAsNullLiteral() {

        assertThat(SafeToStringWriter.of(EMPLOYEE).collectionField(ROLES_FIELD, null).build())
            .isEqualTo("Employee(roles=null)");
    }

    @Test
    void shouldSummariseMapBySize() {

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).mapField("attributes", Map.of("k1", "v1", "k2", "v2")).build();

        assertThat(rendered).isEqualTo("Employee(attributes=[size=2])");
    }

    @Test
    void shouldRenderRelationshipByIdOnly() {

        final NamedCompany company = new NamedCompany(COMPANY_ID, COMPANY_NAME);

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).relationshipField(COMPANY_FIELD, company, NamedCompany::id).build();

        assertThat(rendered).isEqualTo("Employee(company=NamedCompany(id=" + COMPANY_ID_TEXT + "))");
    }

    @Test
    void shouldRenderNullRelationshipAsNullLiteral() {

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).relationshipField(COMPANY_FIELD, null, Object::toString).build();

        assertThat(rendered).isEqualTo("Employee(company=null)");
    }

    @Test
    void shouldRenderRelationshipWithNullId() {

        final NullableIdCompany company = new NullableIdCompany(null);

        final String rendered
            = SafeToStringWriter.of(EMPLOYEE).relationshipField(COMPANY_FIELD, company, NullableIdCompany::id).build();

        assertThat(rendered).isEqualTo("Employee(company=NullableIdCompany(id=null))");
    }

    @Test
    void shouldRejectNullIdExtractor() {

        assertThatThrownBy(() -> SafeToStringWriter.of(EMPLOYEE).relationshipField(COMPANY_FIELD, "x", null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldRejectNullClassName() {

        assertThatThrownBy(() -> SafeToStringWriter.of(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldComposeMixedFieldTypesInDeclarationOrder() {

        final NamedCompany company = new NamedCompany(COMPANY_ID, COMPANY_NAME);

        final String rendered = SafeToStringWriter.of(EMPLOYEE)
            .field("id", COMPOSITE_ID)
            .field(NAME_FIELD, "Ada")
            .maskedField(PASSWORD_FIELD, "secret", MaskStrategy.FULL)
            .collectionField(ROLES_FIELD, List.of(USER_ROLE))
            .relationshipField(COMPANY_FIELD, company, NamedCompany::id)
            .build();

        assertThat(rendered).isEqualTo("Employee(id=42, name=Ada, password=***, roles=[size=1], "
            + "company=NamedCompany(id="
            + COMPANY_ID_TEXT
            + "))");
    }

    /**
     * Relationship fixture exposing an id and a display name.
     *
     * @param id   the company id used by the relationship renderer
     * @param name the company display name (not rendered)
     */
    private record NamedCompany(UUID id, String name) {}

    /**
     * Relationship fixture exposing a nullable id.
     *
     * @param id the nullable company id
     */
    private record NullableIdCompany(@Nullable UUID id) {}
}
