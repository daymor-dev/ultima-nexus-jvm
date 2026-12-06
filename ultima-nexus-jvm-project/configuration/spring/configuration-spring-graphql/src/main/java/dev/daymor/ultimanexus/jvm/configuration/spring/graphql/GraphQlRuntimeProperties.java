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

package dev.daymor.ultimanexus.jvm.configuration.spring.graphql;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The GraphQL runtime switches of an application under the {@code ultima-nexus.graphql} prefix.
 *
 * <p>
 * GraphQlRuntimePostProcessor translates the key into the Spring-native setting named on the matching component. The
 * native key keeps working and wins where an application sets both. A key left unset contributes nothing.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.graphql.graphiql-enabled = true
 * }
 *
 * @param  graphiqlEnabled whether the GraphiQL page is served at {@code /graphiql}; translates into
 *                         {@code spring.graphql.graphiql.enabled}.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@ConfigurationProperties(prefix = GraphQlRuntimeProperties.PREFIX)
public record GraphQlRuntimeProperties(@Nullable Boolean graphiqlEnabled) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.graphql";
}
