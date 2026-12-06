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

/**
 * Local account contracts.
 *
 * <p>
 * The seams of the local account module: the {@code AccountDirectory} an application implements to keep its own
 * account entity, the {@code SignInStates}, {@code SignInSessions} and {@code RefreshTokens} output ports a store
 * implements, the {@code AccountPolicy}, {@code PasswordBlocklist} and {@code AccountEvents} hooks, and the
 * messages and refusals of the sign-in and refresh flows. Every operation returns a {@code Flow.Publisher}, so the
 * blocking and the reactive stack share one contract.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.account;

import org.jspecify.annotations.NullMarked;
