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

package dev.daymor.ultimanexus.jvm.infrastructure.account.store;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.FederatedLinks;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;

/**
 * The four stores of one stack, named for the report of a parameterized test.
 *
 * @param  name          names the stack in the report.
 * @param  directory     the account directory.
 * @param  states        the sign-in states.
 * @param  sessions      the sign-in sessions.
 * @param  tokens        the refresh tokens.
 * @param  oneTimeTokens the one-time code store.
 * @param  links         the federated link store.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record Stores(
    String name, AccountDirectory directory, SignInStates states, SignInSessions sessions, RefreshTokens tokens,
    OneTimeTokens oneTimeTokens, FederatedLinks links) {

    @Override
    public String toString() {

        return name;
    }
}
