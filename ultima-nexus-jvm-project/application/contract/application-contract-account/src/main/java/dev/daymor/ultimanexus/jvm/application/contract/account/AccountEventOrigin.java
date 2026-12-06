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
 * Who caused an event that can be caused in two ways: a sign-in, or the owner of the account acting while signed in.
 *
 * <p>
 * It lets an application mail only what the owner did (a sign-in already sends the module's own notice, and the person
 * has just signed in), without reading a provider subject or an address: the event never carries either.
 * </p>
 *
 * {@snippet :
 *
 * if (event.type() == AccountEventType.FEDERATED_LINKED && event.origin() == AccountEventOrigin.OWNER) {
 *
 *     // mail the "new way to sign in" notice
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum AccountEventOrigin {

    /** A sign-in caused it, for example a provider that vouched for the address of an existing account. */
    SIGN_IN,

    /** The signed-in owner caused it, for example by connecting or removing a provider. */
    OWNER
}
