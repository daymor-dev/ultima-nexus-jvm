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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests the preview a read grant declares: the grant seen as a preview opens on the preview states, keeps its
 * issuer checks, and the rows a preview answers hand their values back typed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipPreviewTest {

    /** The grant entity's property pointing at the owned row. */
    private static final String ROW_ID = "rowId";

    /** The grant entity's subject property. */
    private static final String INVITEE = "invitee";

    /** The owned entity's persistence type. */
    private static final String ROW_TYPE = "com.acme.RowEntity";

    /** The state that previews the row. */
    private static final String INVITED = "INVITED";

    /** The previewed property. */
    private static final String NAME = "name";

    /** The previewed value. */
    private static final String TITLE = "Road trip";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The grant: ACCEPTED opens the row, INVITED previews its name. */
    private static final OwnershipPolicy.ReadGrant GRANT = new OwnershipPolicy.ReadGrant("com.acme.ShareEntity", ROW_ID,
        INVITEE, "status", List.of("ACCEPTED"), "inviter", ROW_TYPE, OWNER, List.of(INVITED), List.of(NAME));

    @Test
    void shouldSeeTheGrantAsOpenOnThePreviewStatesWithTheSameIssuerChecks() {

        final OwnershipPolicy.ReadGrant preview = GRANT.asPreview();

        assertThat(preview.whenValues()).containsExactly(INVITED);
        assertThat(preview.verifiesIssuer()).isTrue();
        assertThat(preview.targetType()).isEqualTo(ROW_TYPE);
        assertThat(preview.previewFields()).containsExactly(NAME);
        assertThat(preview.previews()).isFalse();
    }

    @Test
    void shouldListOnlyTheGrantsThatDeclareOnePreview() {

        final OwnershipPolicy.ReadGrant plain
            = new OwnershipPolicy.ReadGrant("com.acme.OtherEntity", ROW_ID, INVITEE, "", List.of());
        final OwnershipPolicy policy
            = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withGrants(List.of(plain, GRANT));

        assertThat(policy.previewGrants()).containsExactly(GRANT);
        assertThat(policy.withGrants(List.of(plain)).previewGrants()).isEmpty();
    }

    @Test
    void shouldHandTheValuesOfOnePreviewRowBackTyped() {

        final UUID id = UUID.randomUUID();
        final OwnershipPreviewRow row = new OwnershipPreviewRow(id, Arrays.asList(TITLE, null));

        assertThat(row.id(UUID.class)).isEqualTo(id);
        assertThat(row.value(0, String.class)).isEqualTo(TITLE);
        assertThat(row.value(1, String.class)).isNull();
        assertThatThrownBy(() -> row.value(0, Integer.class)).isInstanceOf(ClassCastException.class);
    }
}
