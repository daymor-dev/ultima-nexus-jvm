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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.quota;

import org.springframework.beans.factory.config.BeanPostProcessor;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReactiveJobHandler;

/**
 * Wraps every job handler bean so that a {@code QuotaExhausted} it lets propagate reschedules the job at the instant
 * the quota opens.
 *
 * <p>
 * Registered only when the quota governor is enabled and the job contract is on the classpath.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * static BeanPostProcessor quotaRetries() {
 *
 *     return new QuotaRetryJobHandlers();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class QuotaRetryJobHandlers implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        Object wrapped = bean;

        if (bean instanceof JobHandler handler && !(bean instanceof QuotaRetryJobHandler)) {

            wrapped = new QuotaRetryJobHandler(handler);
        } else if (bean instanceof ReactiveJobHandler handler && !(bean instanceof ReactiveQuotaRetryJobHandler)) {

            wrapped = new ReactiveQuotaRetryJobHandler(handler);
        }
        return wrapped;
    }
}
