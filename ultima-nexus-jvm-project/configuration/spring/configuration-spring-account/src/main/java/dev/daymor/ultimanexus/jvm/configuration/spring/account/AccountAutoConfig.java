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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.SecurityFilterChainProperties;

/**
 * Wires the local account module: the settings and hooks, the session services, the credential flows, the federated
 * link policy and the start-up bootstrap.
 *
 * <p>
 * Every hook an application can supply has a default beneath it: an {@code AccountPolicy} (open registration, the
 * role {@code USER}, or what {@code ultima-nexus.account.policy.*} says), an {@code AccountMailComposer} (English),
 * a {@code PasswordBlocklist} (added to the bundled list), an {@code AccountEvents} listener, the stores and the
 * {@code AccountDirectory}. What has no default fails start-up naming it: the signing secret of the access tokens,
 * the mail transport, the database client and the scheduling port.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.security.filter-chain.jwt.signing-secret = ${ACCOUNT_JWT_SECRET}
 * ultima-nexus.account.web.path = /auth
 * }
 *
 * @author Malcolm Rozé
 * @see    AccountProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = {
    AccountReactiveStoresAutoConfig.class, AccountBlockingStoresAutoConfig.class
}, afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.JwtSigningKeyConfig")
@ConditionalOnProperty(prefix = AccountProperties.PREFIX, name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties({
    AccountProperties.class, SecurityFilterChainProperties.class
})
@Import({
    AccountSettingsConfig.class, AccountSessionConfig.class, AccountSupportConfig.class, AccountFlowConfig.class,
    AccountErasureConfig.class, AccountTransactionConfig.class, AccountDeletionConfig.class,
    AccountFederatedConfig.class, AccountStartupConfig.class
})
public class AccountAutoConfig {}
