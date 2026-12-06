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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.io.Serial;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * The user an OIDC federated sign-in authenticates: the application's own
 * account, keeping the id token the provider signed.
 *
 * <p>
 * The OIDC peer of {@link FederatedAccountUser}, separate because an OIDC
 * sign-in must keep its id token — it is what the provider signed, and
 * discarding it would leave the principal unable to prove anything it asserts.
 * Its {@linkplain #getName() name} is likewise the linked account's
 * identifier, so ownership and auditing record the account, not the
 * provider's subject.
 * </p>
 *
 * {@snippet :
 *
 * @GetMapping("/me")
 * String me(@AuthenticationPrincipal FederatedAccountOidcUser user) {
 *
 *     return user.getName() + " signed in at " + user.getIdToken().getIssuer();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedAccountUser
 * @see    FederatedPrincipalMapper
 * @since  0.9.0
 */
public final class FederatedAccountOidcUser extends DefaultOidcUser {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The linked account's identifier. */
    private final String accountId;

    /** The linked account's display name. */
    private final String accountName;

    /**
     * Creates the user from the linked account and what the provider returned.
     *
     * @param account      The account the linker resolved the person to.
     * @param provided     The OIDC user the provider returned.
     * @param subjectClaim The claim holding the provider's identifier for the
     *                     person.
     */
    public FederatedAccountOidcUser(final Principal account, final OidcUser provided, final String subjectClaim) {

        super(FederatedAccountLink.authoritiesOf(account), provided.getIdToken(), provided.getUserInfo(), subjectClaim);
        this.accountId = account.id();
        this.accountName = account.name();
    }

    /**
     * The linked account's identifier, which Spring Security reports as the
     * authentication's name.
     *
     * {@snippet :
     *
     * String owner = authentication.getName(); // the account id, never the provider's subject
     * }
     *
     * @return The account identifier.
     */
    @Override
    public String getName() {

        return accountId;
    }

    /**
     * The linked account's display name.
     *
     * {@snippet :
     *
     * String greeting = "Hello, " + user.getAccountName();
     * }
     *
     * @return The display name.
     */
    public String getAccountName() {

        return accountName;
    }

    /**
     * The provider's own identifier for the person.
     *
     * {@snippet :
     *
     * String subject = user.getProviderSubject(); // the id token's subject for a Google sign-in
     * }
     *
     * @return The value of the registration's subject claim, as text.
     */
    public String getProviderSubject() {

        return super.getName();
    }

    @Override
    public boolean equals(final @Nullable Object other) {

        return super.equals(other)
            && other instanceof final FederatedAccountOidcUser that
            && accountName.equals(that.accountName);
    }

    @Override
    public int hashCode() {

        return Objects.hash(super.hashCode(), accountName);
    }
}
