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

package dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.patch;

import com.dslplatform.json.DslJson;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.patch.DslJsonBodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

/**
 * Spring Boot auto-configuration that registers a DSL-JSON-backed
 * {@link BodyDeserializer} bean for the PATCH parser stack.
 *
 * <p>
 * Activates when a {@link DslJson} bean is present (typically
 * supplied by the framework's
 * {@code configuration-spring-dsljson-serializer} module). Once
 * this bean appears on the context, the {@code MergePatchParser}
 * and {@code JsonPatchParser} beans from {@code PatchAutoConfig}
 * light up automatically, completing the PATCH parser stack.
 * Backs off whenever the application supplies its own
 * {@link BodyDeserializer} bean.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(DslJsonPatchAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonBodyDeserializer
 * @since  0.9.0
 */
@AutoConfiguration(afterName = DslJsonPatchAutoConfig.DSLJSON_SERIALIZER_CONFIG)
@ConditionalOnClass(DslJsonBodyDeserializer.class)
public class DslJsonPatchAutoConfig {

    /**
     * FQN of the DSL-JSON serializer auto-configuration that registers the
     * {@code DslJson} bean.
     *
     * <p>
     * The deserializer below is {@code @ConditionalOnBean(DslJson.class)}, and a
     * bean condition only sees what has already been registered. Without this
     * ordering the condition can be evaluated before the engine exists, the
     * deserializer silently backs off, and the PATCH surface falls through to
     * whichever other implementation is on the classpath.
     * </p>
     */
    static final String DSLJSON_SERIALIZER_CONFIG
        = "dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer.DslJsonSerializerAutoConfig";

    /**
     * Default DSL-JSON-backed {@link BodyDeserializer} bean. Backs
     * off when the application supplies its own.
     *
     * @param  dslJson The application's DSL-JSON engine.
     * @return         The DSL-JSON-backed body deserializer.
     */
    @Bean
    @ConditionalOnBean(DslJson.class)
    @ConditionalOnMissingBean
    public BodyDeserializer dslJsonPatchBodyDeserializer(final DslJson<Object> dslJson) {

        return new DslJsonBodyDeserializer(dslJson);
    }
}
