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
 * Drives a federated (OAuth 2.0 / OpenID Connect) sign-in end to end in a
 * functional test, without any real provider.
 *
 * <p>
 * {@link StubIdentityProvider} is an in-process OpenID Connect provider the
 * application discovers through Spring Boot's own properties;
 * {@link FederatedSignInBrowser} plays the browser, one redirect at a time,
 * so a test can assert on each hop or alter what the provider sends back.
 * Everything between them is the application's real sign-in: its state and
 * PKCE, the callback, the code exchange, the ID-token verification, the
 * account link and the session.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.security.federated;

import org.jspecify.annotations.NullMarked;
