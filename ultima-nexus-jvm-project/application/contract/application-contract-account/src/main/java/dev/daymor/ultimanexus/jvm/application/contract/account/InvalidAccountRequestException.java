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
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * A submitted value breaks a rule that does not depend on what the application already stores: a password the
 * policy refuses, a username of the wrong shape, an address that is not one.
 *
 * <p>
 * The reasons are shown to the caller, so they name the rule and never a stored value: a refusal that depended on
 * stored state would tell an unauthenticated caller who is registered.
 * </p>
 *
 * {@snippet :
 *
 * throw new InvalidAccountRequestException(List.of("The password must have at least 15 characters."));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class InvalidAccountRequestException extends BaseException {

    /** The code a rejected value is reported under. */
    public static final String CODE = "invalid_account_request";

    @Serial
    private static final long serialVersionUID = -3529038866139214302L;

    /** The rules broken, in words fit to show. */
    private final String[] reasonLines;

    /**
     * Creates the exception.
     *
     * @param reasons the rules broken, in words fit to show.
     */
    public InvalidAccountRequestException(final List<String> reasons) {

        super(CODE, String.join(" ", reasons));
        this.reasonLines = reasons.toArray(String[]::new);
    }

    /**
     * The rules the request broke.
     *
     * @return the reasons, in words fit to show.
     */
    public List<String> reasons() {

        return List.of(reasonLines);
    }
}
