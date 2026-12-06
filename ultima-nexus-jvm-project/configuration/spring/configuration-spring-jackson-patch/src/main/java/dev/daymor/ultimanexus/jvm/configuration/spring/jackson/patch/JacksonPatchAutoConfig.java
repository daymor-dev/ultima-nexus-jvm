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

package dev.daymor.ultimanexus.jvm.configuration.spring.jackson.patch;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration;
import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.datatype.hibernate7.Hibernate7Module;

import dev.daymor.ultimanexus.jvm.infrastructure.jackson.patch.JacksonBodyDeserializer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer;

/**
 * Spring Boot auto-configuration that registers a Jackson-backed
 * {@link BodyDeserializer} bean for the PATCH parser stack.
 *
 * <p>
 * Activates when a {@link JsonMapper} bean is present
 * (Spring Boot 4's {@code JacksonAutoConfiguration} registers one
 * named {@code jacksonJsonMapper} by default — the Jackson 3
 * default mapper). The Jackson 3 {@link JsonMapper} extends the
 * Jackson 3 {@link ObjectMapper}, so the resulting body deserializer
 * works against the same shared mapper the rest of the application
 * uses. Once this bean appears on the context, the
 * {@code MergePatchParser} and {@code JsonPatchParser} beans from
 * {@code PatchAutoConfig} light up automatically, completing the
 * PATCH parser stack. Backs off whenever the application supplies
 * its own {@link BodyDeserializer} bean.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(JacksonPatchAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    JacksonBodyDeserializer
 * @since  0.9.0
 */
// The DSL-JSON deserializer, when present, is a deliberate stack choice: the base starter brings
// Jackson to every application, so on a DSL-JSON stack BOTH deserializers are on the classpath and
// whichever auto-configuration ran first would win by @ConditionalOnMissingBean. Ordering this one
// after the DSL-JSON config makes the outcome the declared stack rather than classpath order.
@AutoConfiguration(after = JacksonAutoConfiguration.class, afterName = JacksonPatchAutoConfig.DSLJSON_PATCH_CONFIG)
@ConditionalOnClass(JacksonBodyDeserializer.class)
public class JacksonPatchAutoConfig {

    /** FQN of the DSL-JSON patch auto-configuration ordered before this one. */
    static final String DSLJSON_PATCH_CONFIG
        = "dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.patch.DslJsonPatchAutoConfig";

    /**
     * FQN of the DSL-JSON body deserializer. The base starter puts Jackson on
     * every application's classpath, so on a DSL-JSON stack both deserializers
     * are present and {@code @ConditionalOnMissingBean} alone would hand the
     * PATCH surface to whichever auto-configuration happened to run first —
     * which is not the serializer the rest of the application uses. Presence of
     * the DSL-JSON deserializer is a deliberate stack choice, so this one backs
     * off for it.
     */
    static final String DSLJSON_BODY_DESERIALIZER
        = "dev.daymor.ultimanexus.jvm.infrastructure.dsljson.patch.DslJsonBodyDeserializer";

    /**
     * Default Jackson-backed {@link BodyDeserializer} bean. Backs
     * off when the application supplies its own.
     *
     * @param  objectMapper The application's Jackson
     *                      {@link JsonMapper} (the Jackson 3
     *                      default mapper Spring Boot 4 registers).
     * @return              The Jackson-backed body deserializer.
     */
    @Bean
    @ConditionalOnBean(JsonMapper.class)
    @ConditionalOnMissingBean
    @ConditionalOnMissingClass(DSLJSON_BODY_DESERIALIZER)
    public BodyDeserializer jacksonPatchBodyDeserializer(final JsonMapper objectMapper) {

        return new JacksonBodyDeserializer(objectMapper);
    }

    /**
     * Registers the Jackson 3 Hibernate module on the auto-configured
     * {@link JsonMapper} so lazy-loaded proxies and uninitialized
     * persistent collections serialize without tripping
     * {@code LazyInitializationException} during response-body
     * serialization.
     *
     * <p>
     * The module reference lives in this nested configuration rather
     * than on the enclosing class so the enclosing class never loads
     * the optional {@code Hibernate7Module} type: an app on a
     * different persistence stack (R2DBC, jOOQ) has neither the module
     * nor Hibernate on its classpath, and the {@link ConditionalOnClass}
     * gate keeps this whole nested configuration out of the context —
     * the enclosing auto-configuration still activates. The module is
     * therefore a {@code compileOnly} dependency here, provided at
     * runtime only by the Hibernate-backed starter.
     * </p>
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(name = {
        "tools.jackson.datatype.hibernate7.Hibernate7Module", "org.hibernate.SessionFactory"
    })
    static class Hibernate7ModuleConfiguration {

        /**
         * With this module in place an uninitialized lazy collection
         * serialises as JSON {@code null}; an explicitly-initialized
         * lazy collection serialises normally. Eager collections are
         * unaffected.
         *
         * @return The {@link JsonMapperBuilderCustomizer} that adds the
         *         {@code Hibernate7Module} to the
         *         {@link JsonMapper.Builder} used by Spring Boot's
         *         {@code JacksonAutoConfiguration}.
         */
        @Bean
        JsonMapperBuilderCustomizer hibernate7ModuleCustomizer() {

            return builder -> builder.addModule(new Hibernate7Module());
        }
    }
}
