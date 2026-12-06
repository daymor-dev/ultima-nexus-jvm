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

package dev.daymor.ultimanexus.jvm.application.contract.account;

/**
 * Where an account stands: whether it may sign in.
 *
 * {@snippet :
 *
 * boolean mayAuthenticate = account.status() == AccountStatus.ACTIVE;
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum AccountStatus {

    /** Registered, its address not yet confirmed; it cannot sign in. */
    PENDING,

    /** Confirmed and in good standing; the only status that signs in. */
    ACTIVE,

    /** Switched off by an administrator or by its owner; it cannot sign in. */
    DISABLED
}
