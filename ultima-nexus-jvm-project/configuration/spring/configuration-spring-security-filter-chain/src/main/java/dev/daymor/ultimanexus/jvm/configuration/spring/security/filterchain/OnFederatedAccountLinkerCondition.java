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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;

import dev.daymor.ultimanexus.jvm.application.contract.security.FederatedAccountLinker;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveFederatedAccountLinker;

/**
 * Matches when the application supplies an account link of either shape.
 *
 * <p>
 * The reactive federated sign-in accepts a non-blocking
 * {@link ReactiveFederatedAccountLinker} and falls back to a blocking
 * {@link FederatedAccountLinker}; without either there is no one to say which
 * account a person is, and the flow stays off rather than guessing.
 * </p>
 *
 * {@snippet :
 *
 * @Conditional(OnFederatedAccountLinkerCondition.class)
 * class ReactiveFederatedLoginConfig {}
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFederatedLoginConfig
 * @since  0.9.0
 */
class OnFederatedAccountLinkerCondition extends AnyNestedCondition {

    /** Creates the condition, evaluated once bean definitions are known. */
    OnFederatedAccountLinkerCondition() {

        super(ConfigurationPhase.REGISTER_BEAN);
    }

    /** Matches a non-blocking account link. */
    @ConditionalOnBean(ReactiveFederatedAccountLinker.class)
    static class ReactiveLinkerPresent {

        // Condition marker: only its annotation is read
    }

    /** Matches a blocking account link. */
    @ConditionalOnBean(FederatedAccountLinker.class)
    static class BlockingLinkerPresent {

        // Condition marker: only its annotation is read
    }
}
