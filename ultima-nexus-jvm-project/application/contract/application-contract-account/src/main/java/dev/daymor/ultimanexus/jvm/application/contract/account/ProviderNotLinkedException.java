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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.io.Serial;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * The account has no link to the provider asked for.
 *
 * <p>
 * An adapter answers {@code 404}. It reveals nothing a signed-in owner does not already see in their own list.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> removed = links.remove(accountId, claims, "gitlab"); // may fail with this exception
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ProviderNotLinkedException extends BaseException {

    /** The code the refusal is reported under. */
    public static final String CODE = "provider_not_linked";

    @Serial
    private static final long serialVersionUID = -5384992106718467721L;

    /** Creates the exception. */
    public ProviderNotLinkedException() {

        super(CODE, "The account has no link to this provider.");
    }
}
