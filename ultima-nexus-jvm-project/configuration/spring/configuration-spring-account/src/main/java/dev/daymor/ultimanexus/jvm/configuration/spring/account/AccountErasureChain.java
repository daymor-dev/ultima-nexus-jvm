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

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;

/**
 * The erasures an account deletion runs, in order: the framework's owner erasure first, then the application's.
 *
 * {@snippet :
 *
 * AccountErasureChain chain = new AccountErasureChain(List.of(erasure));
 * }
 *
 * @param  erasures the erasures, in the order they run.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
record AccountErasureChain(List<AccountErasure> erasures) {

    /**
     * Canonical constructor copying the list.
     *
     * @param erasures the erasures, in the order they run.
     */
    AccountErasureChain {

        erasures = List.copyOf(erasures);
    }
}
