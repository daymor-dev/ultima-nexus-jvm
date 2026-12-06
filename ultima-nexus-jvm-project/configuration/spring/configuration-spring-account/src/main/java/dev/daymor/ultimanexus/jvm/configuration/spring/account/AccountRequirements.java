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

package dev.daymor.ultimanexus.jvm.configuration.spring.account;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Resolves the collaborators the account module cannot run without, failing start-up with a message that names the
 * missing one and what to set.
 *
 * <p>
 * An application that adds the module wants sign-in to work. One whose tokens cannot be signed, whose mails cannot
 * be sent or that has no database client would otherwise start and fail on the first request, or worse, start with
 * a module that quietly does less than it promises.
 * </p>
 *
 * {@snippet :
 *
 * JwtEncoder encoder = AccountRequirements.require(encoders, "a JwtEncoder", "set a signing secret");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AccountRequirements {

    /** Opens every message. */
    private static final String PREFIX = "The local account module is active but ";

    private AccountRequirements() {

        // Not instantiable
    }

    /**
     * The collaborator, or a failure naming it.
     *
     * @param  <T>      the type of the collaborator.
     * @param  provider the candidates.
     * @param  what     names the missing collaborator.
     * @param  remedy   says how to supply it.
     * @return          the collaborator.
     */
    static <T> T require(final ObjectProvider<T> provider, final String what, final String remedy) {

        final T found = provider.getIfAvailable();

        if (found == null) {

            throw missing(what, remedy);
        }
        return found;
    }

    /**
     * The failure for a missing collaborator.
     *
     * @param  what   names the missing collaborator.
     * @param  remedy says how to supply it.
     * @return        the failure.
     */
    static IllegalStateException missing(final String what, final String remedy) {

        return new IllegalStateException(PREFIX + "there is no " + what + ": " + remedy);
    }

    /**
     * The failure for an unusable setting.
     *
     * @param  property the setting.
     * @param  problem  what is wrong with it.
     * @param  cause    the underlying failure, or {@code null}.
     * @return          the failure.
     */
    static IllegalStateException invalid(final String property, final String problem, final @Nullable Throwable cause) {

        return new IllegalStateException(PREFIX + property + " is not usable: " + problem, cause);
    }
}
