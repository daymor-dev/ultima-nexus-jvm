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
 * Functional test interfaces for Spring Security-enforced
 * endpoints.
 *
 * <p>
 * Provides {@link FTSecurityTestBase} (shared template methods
 * for issuing authenticated and unauthenticated requests) and
 * {@link FTSecuredAccessTest} (default tests asserting 401 on
 * missing credentials, 403 on insufficient role, 200 on
 * authorised role, CSRF enforcement on writes, and Bearer JWT
 * acceptance).
 * </p>
 *
 * <p>
 * The authentication side is supplied by {@link SecuredFtTestConfig}
 * (an HMAC {@code JwtDecoder} plus a {@link JwtTestFactory} bean):
 * importing it and enabling the framework's filter chain lets the
 * generated functional test mint role-bearing bearer tokens that the
 * application's security chain accepts.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.security;

import org.jspecify.annotations.NullMarked;
