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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TokenTenant}: under claim resolution the tenant comes only from the validated token, a
 * caller whose token names none is refused, and a tenant header that disagrees with the token is refused.
 *
 * @author Malcolm Rozé
 */
class TokenTenantTest {

    /** The claim the tenant is read from. */
    private static final String CLAIM = "tenant_id";

    /** The token's tenant. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    @Test
    void shouldBindClaimWhenTokenNamesTenant() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, ACME), CLAIM, null);

        assertThat(resolved).isEqualTo(new TokenTenant.Bound(ACME));
    }

    @Test
    void shouldBindNothingWhenNobodyIsAuthenticated() {

        final TokenTenant resolved = TokenTenant.resolve(null, CLAIM, GLOBEX);

        assertThat(resolved).isEqualTo(TokenTenant.ANONYMOUS);
    }

    @Test
    void shouldRefuseWhenTheTokenNamesNoTenant() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of("sub", "alice"), CLAIM, null);

        assertThat(resolved).isInstanceOfSatisfying(TokenTenant.Refused.class,
            refused -> assertThat(refused.code()).isEqualTo(TokenTenant.TENANT_CLAIM_REQUIRED));
    }

    @Test
    void shouldRefuseWhenTheHeaderIsTheOnlyTenantNamed() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(), CLAIM, ACME);

        assertThat(resolved).isInstanceOfSatisfying(TokenTenant.Refused.class,
            refused -> assertThat(refused.code()).isEqualTo(TokenTenant.TENANT_CLAIM_REQUIRED));
    }

    @Test
    void shouldRefuseWhenTheClaimIsBlank() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, " "), CLAIM, null);

        assertThat(resolved).isInstanceOf(TokenTenant.Refused.class);
    }

    @Test
    void shouldRefuseWhenTheClaimIsNotOneValue() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, List.of(ACME, GLOBEX)), CLAIM, null);

        assertThat(resolved).isInstanceOf(TokenTenant.Refused.class);
    }

    @Test
    void shouldBindNumericClaimAsDecimalText() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, 42L), CLAIM, null);

        assertThat(resolved).isEqualTo(new TokenTenant.Bound("42"));
    }

    @Test
    void shouldRefuseWhenTheHeaderDisagreesWithTheToken() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, ACME), CLAIM, GLOBEX);

        assertThat(resolved).isInstanceOfSatisfying(TokenTenant.Refused.class,
            refused -> assertThat(refused.code()).isEqualTo(TokenTenant.TENANT_MISMATCH));
    }

    @Test
    void shouldBindTheClaimWhenTheHeaderAgreesWithTheToken() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, ACME), CLAIM, ACME);

        assertThat(resolved).isEqualTo(new TokenTenant.Bound(ACME));
    }

    @Test
    void shouldIgnoreBlankHeader() {

        final TokenTenant resolved = TokenTenant.resolve(Map.of(CLAIM, ACME), CLAIM, "");

        assertThat(resolved).isEqualTo(new TokenTenant.Bound(ACME));
    }

    @Test
    void shouldRenderRefusalAsProblemDocument() {

        final TokenTenant.Refused refused
            = (TokenTenant.Refused) TokenTenant.resolve(Map.of(CLAIM, ACME), CLAIM, GLOBEX);

        assertThat(refused.problemDocument()).contains("\"status\":403")
            .contains("\"code\":\"tenant_mismatch\"")
            .doesNotContain(GLOBEX)
            .doesNotContain(ACME);
    }
}
