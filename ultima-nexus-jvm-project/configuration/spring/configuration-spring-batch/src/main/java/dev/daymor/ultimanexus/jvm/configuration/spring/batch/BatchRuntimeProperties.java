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

package dev.daymor.ultimanexus.jvm.configuration.spring.batch;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The batch launch settings of an application, under the {@code ultima-nexus.batch} prefix.
 *
 * <p>
 * BatchRuntimePostProcessor translates each key into the Spring-native setting named on the matching component. The
 * native key keeps working and wins where an application sets both. A key left unset contributes nothing.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.batch.launch-on-startup = false
 * ultima-nexus.batch.initialize-schema = always
 * }
 *
 * @param  launchOnStartup  whether Spring Batch launches every job at startup; translates into
 *                          {@code spring.batch.job.enabled}.
 * @param  initializeSchema whether Spring Batch creates its schema ({@code always}, {@code embedded} or
 *                          {@code never}); translates into {@code spring.batch.jdbc.initialize-schema}.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
@ConfigurationProperties(prefix = BatchRuntimeProperties.PREFIX)
public record BatchRuntimeProperties(@Nullable Boolean launchOnStartup, @Nullable String initializeSchema) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.batch";
}
