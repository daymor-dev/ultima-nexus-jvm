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

package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Runtime configuration for
 * {@link SpringSecurityAuditorAwareAutoConfig}.
 *
 * <p>
 * Bound from the {@code ultima-nexus.security.auditor.*} property
 * tree. When {@link #claim()} is non-blank and the current
 * authentication carries a JWT principal, the framework writes the
 * value of that claim into {@code @CreatedBy} / {@code @LastModifiedBy}
 * columns. Otherwise the auditor falls back to
 * {@code Authentication.getName()}, which itself resolves to the
 * {@code sub} claim by default for JWT principals.
 * </p>
 *
 * <p>
 * Typical overrides — pick the claim that uniquely and stably
 * identifies the user in <i>your</i> identity provider:
 * </p>
 * <ul>
 * <li>{@code email} — when the IdP guarantees email immutability;</li>
 * <li>{@code preferred_username} — Keycloak-style display name;</li>
 * <li>{@code oid} — Azure AD object id;</li>
 * <li>{@code uid} — generic stable user id.</li>
 * </ul>
 *
 * {@snippet :
 * # application.yaml
 * # ultima-nexus:
 * #   security:
 * #     auditor:
 * #       claim: email
 * }
 *
 * @param  claim Optional JWT claim name to read for the auditor
 *               value. When {@code null} or blank, the auditor uses
 *               {@code Authentication.getName()} (defaults to the
 *               {@code sub} claim for JWT principals).
 * @author       Malcolm Rozé
 * @see          SpringSecurityAuditorAwareAutoConfig
 * @since        0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.security.auditor")
public record SpringSecurityAuditorAwareProperties(@Nullable String claim) {}
