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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.security.FieldDisclosureDecisions;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ExportColumns}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExportColumnsTest {

    /** The role lifting both field restrictions in the showcase DTO. */
    private static final String READER_ROLE = "ROLE_AUDITOR";

    /** The unrestricted property. */
    private static final String NAME = "name";

    /** The property restricted to a masked form. */
    private static final String EMAIL = "email";

    /** The property excluded outright from the document. */
    private static final String TAX_ID = "taxId";

    /** The header label of the unrestricted property. */
    private static final String NAME_HEADER = "Name";

    /** The header label of the masked property. */
    private static final String EMAIL_HEADER = "E-mail";

    /** The candidate properties, in document order. */
    private static final List<String> PROPERTIES = List.of(NAME, EMAIL, TAX_ID);

    private static ExportColumns columnsFor(final Set<String> grantedRoles) {

        final Map<String, RuntimeRestrictedFieldConfig> config = new LinkedHashMap<>();
        config.put(EMAIL, new RuntimeRestrictedFieldConfig(Set.of(READER_ROLE), true, false, MaskStrategy.DOMAIN_ONLY));
        config.put(TAX_ID, new RuntimeRestrictedFieldConfig(Set.of(READER_ROLE), true, false, MaskStrategy.EXCLUDE));

        final RestrictedFieldRegistry registry = dtoType -> config;

        final SecurityContextAccessor accessor = new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                return Optional.empty();
            }

            @Override
            public boolean hasRole(final String role) {

                return grantedRoles.contains(role);
            }

            @Override
            public Set<String> currentRoles() {

                return grantedRoles;
            }
        };

        return new ExportColumns(new FieldDisclosureDecisions(registry, accessor));
    }

    @Test
    void shouldDropExcludedColumnFromHeaderWhenCallerLacksRole() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of());

        // Act
        final List<ExportColumn> resolved = columns.resolve(Object.class, PROPERTIES);

        // Assert
        assertThat(resolved).extracting(ExportColumn::header).containsExactly(NAME, EMAIL);
    }

    @Test
    void shouldMaskRestrictedColumnWhenCallerLacksRole() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of());

        // Act
        final List<ExportColumn> resolved = columns.resolve(Object.class, PROPERTIES);

        // Assert
        assertThat(resolved).filteredOn(ExportColumn::isMasked)
            .extracting(ExportColumn::property)
            .containsExactly(EMAIL);
    }

    @Test
    void shouldDiscloseEveryColumnWhenCallerHoldsRole() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of(READER_ROLE));

        // Act
        final List<ExportColumn> resolved = columns.resolve(Object.class, PROPERTIES);

        // Assert
        assertThat(resolved).extracting(ExportColumn::property).containsExactly(NAME, EMAIL, TAX_ID);
        assertThat(resolved).noneMatch(ExportColumn::isMasked);
    }

    @Test
    void shouldPreserveRequestedOrderWhenResolvingColumns() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of(READER_ROLE));
        final List<String> reversed = List.of(TAX_ID, EMAIL, NAME);

        // Act
        final List<ExportColumn> resolved = columns.resolve(Object.class, reversed);

        // Assert
        assertThat(resolved).extracting(ExportColumn::property).containsExactly(TAX_ID, EMAIL, NAME);
    }

    @Test
    void shouldUseExplicitHeaderLabelsWhenProvided() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of(READER_ROLE));

        // Act
        final List<ExportColumn> resolved
            = columns.resolve(Object.class, List.of(NAME, EMAIL), List.of(NAME_HEADER, EMAIL_HEADER));

        // Assert
        assertThat(resolved).extracting(ExportColumn::header).containsExactly(NAME_HEADER, EMAIL_HEADER);
    }

    @Test
    void shouldRejectResolveWhenHeaderCountDiffersFromPropertyCount() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of());

        // Act + Assert
        assertThatThrownBy(() -> columns.resolve(Object.class, List.of(NAME, EMAIL), List.of(NAME_HEADER)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldReturnImmutableColumnListWhenResolved() {

        // Arrange
        final ExportColumns columns = columnsFor(Set.of());

        // Act
        final List<ExportColumn> resolved = columns.resolve(Object.class, PROPERTIES);

        // Assert
        assertThatThrownBy(() -> resolved.add(ExportColumn.visible("x", "X")))
            .isInstanceOf(UnsupportedOperationException.class);
    }
}
