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
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;

/**
 * The user a federated sign-in authenticates: the application's own account,
 * carrying the claims the provider asserted.
 *
 * <p>
 * Its {@linkplain #getName() name} is the linked account's identifier, not
 * the provider's subject. The name is what Spring Security reports as
 * {@code Authentication.getName()}, and everything keyed on the acting
 * person — row ownership, auditing, the framework's own principal accessor —
 * reads it. Were it the provider's subject, a row created by a person signed
 * in through a provider would be stamped with an identifier the application
 * never issued, and would not be found again when the same person arrives
 * with a bearer token.
 * </p>
 *
 * <p>
 * The provider's claims stay available as the attributes, and its own
 * identifier as {@link #getProviderSubject()}.
 * </p>
 *
 * {@snippet :
 *
 * @GetMapping("/me")
 * String me(@AuthenticationPrincipal FederatedAccountUser user) {
 *
 *     return user.getName() + " (" + user.getAccountName() + ")"; // "42 (Alice)"
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FederatedAccountOidcUser
 * @see    FederatedPrincipalMapper
 * @since  0.9.0
 */
public final class FederatedAccountUser extends DefaultOAuth2User {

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
     * @param provided     The user the provider returned.
     * @param subjectClaim The claim holding the provider's identifier for the
     *                     person.
     */
    public FederatedAccountUser(final Principal account, final OAuth2User provided, final String subjectClaim) {

        super(FederatedAccountLink.authoritiesOf(account), provided.getAttributes(), subjectClaim);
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
     * String subject = user.getProviderSubject(); // "583231" for a GitHub sign-in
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
            && other instanceof final FederatedAccountUser that
            && accountName.equals(that.accountName);
    }

    @Override
    public int hashCode() {

        return Objects.hash(super.hashCode(), accountName);
    }
}
