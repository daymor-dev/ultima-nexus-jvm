/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMail;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailType;
import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedIdentity;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Tells the holder of an address that a sign-in provider was linked to the account that holds it because the provider
 * vouched for the address.
 *
 * <p>
 * The mail goes to the address the holder confirmed, never to an address the provider reports, and does not name the
 * provider, so it tells a third party nothing. It is sent after the sign-in: a transport that fails does not undo the
 * link.
 * </p>
 *
 * {@snippet :
 *
 * LinkNotice notice = new LinkNotice(mailer, BackgroundWork.detached());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class LinkNotice {

    /** The claim in which a provider reports the language of the person. */
    private static final String LOCALE_CLAIM = "locale";

    /** Sends the notice. */
    private final AccountMailer mailer;

    /** Runs the notice after the sign-in. */
    private final BackgroundWork background;

    /**
     * Creates the notice.
     *
     * @param mailer     sends the notice.
     * @param background runs it after the sign-in.
     */
    LinkNotice(final AccountMailer mailer, final BackgroundWork background) {

        this.mailer = Objects.requireNonNull(mailer, "mailer");
        this.background = Objects.requireNonNull(background, "background");
    }

    /**
     * Sends the notice for a link just made.
     *
     * @param holder   the account the identity was linked to.
     * @param identity the identity that was linked.
     */
    void tell(final Account holder, final FederatedIdentity identity) {

        final String address = holder.email();

        if (address == null) {

            return;
        }
        background.start(ReactorFlow.toFlow(mailer.send(new AccountMail(AccountMailType.PROVIDER_LINKED, address,
            holder.username(), null, null, localeOf(identity)))));
    }

    private static Locale localeOf(final FederatedIdentity identity) {

        if (identity.claims().get(LOCALE_CLAIM) instanceof final String tag && !tag.isBlank()) {

            final Locale locale = Locale.forLanguageTag(tag);

            if (!locale.getLanguage().isEmpty()) {

                return locale;
            }
        }
        return Locale.ENGLISH;
    }
}
