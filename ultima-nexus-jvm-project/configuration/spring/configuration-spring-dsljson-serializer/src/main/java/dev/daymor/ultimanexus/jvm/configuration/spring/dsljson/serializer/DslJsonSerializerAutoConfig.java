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

package dev.daymor.ultimanexus.jvm.configuration.spring.dsljson.serializer;

import java.util.List;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.runtime.Settings;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer;
import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.security.RestrictedFieldDslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonSerializer;

/**
 * Spring Boot auto-configuration that provides a
 * {@link DslJsonSerializer} bean and its underlying {@link DslJson}
 * instance.
 *
 * <p>
 * This configuration activates automatically when DSL-JSON is on
 * the classpath. It creates a {@link DslJson} instance configured
 * with runtime settings and applies all available
 * {@link DslJsonCustomizer} callbacks before wrapping it in a
 * {@link DslJsonSerializer}. Both beans are guarded by
 * {@code @ConditionalOnMissingBean}, so applications can override
 * them by declaring their own definitions.
 * </p>
 *
 * {@snippet :
 *
 * // The DslJsonSerializer bean is auto-configured and available
 * // for injection:
 * @Autowired
 * private BaseSerializer<byte[]> dslJsonSerializer;
 *
 * byte[] json = dslJsonSerializer.serialize(myObject);
 * }
 *
 * @author Malcolm Rozé
 * @see    DslJsonSerializer
 * @see    DslJsonCustomizer
 * @since  0.9.0
 */
// Both serializer auto-configurations claim the same BaseSerializer slot behind
// @ConditionalOnMissingBean, so whichever is evaluated first wins. Jackson's declares
// `before = JacksonAutoConfiguration`, which put it first whenever both were present — and a build
// that deliberately added DSL-JSON silently kept Jackson. DSL-JSON is opt-in (adding the module IS
// the choice), so it is ordered ahead of the Jackson serializer to make that choice take effect.
// Named rather than class-referenced: the Jackson configuration is a separate module this one must
// not depend on, and beforeName orders against it whether or not it is on the classpath.
@AutoConfiguration(
    beforeName = "dev.daymor.ultimanexus.jvm.configuration.spring.jackson.serializer.JacksonSerializerAutoConfig")
public class DslJsonSerializerAutoConfig {

    /**
     * Creates a {@link DslJsonSerializer} bean backed by the given
     * {@link DslJson} instance.
     *
     * @param  dslJson The {@link DslJson} engine to delegate
     *                 serialization to.
     * @return         The configured {@link DslJsonSerializer}.
     */
    @Bean
    @ConditionalOnMissingBean(BaseSerializer.class)
    public DslJsonSerializer dslJsonSerializer(final DslJson<Object> dslJson) {

        return new DslJsonSerializer(dslJson);
    }

    /**
     * Creates a {@link DslJson} bean initialised with runtime
     * settings and customised by all available
     * {@link DslJsonCustomizer} instances.
     *
     * @param  customizers The {@link DslJsonCustomizer} callbacks
     *                     to apply to the created {@link DslJson}
     *                     instance.
     * @return             The configured {@link DslJson} instance.
     */
    @Bean
    @ConditionalOnMissingBean
    public DslJson<Object> dslJson(final List<DslJsonCustomizer> customizers) {

        // includeServiceLoader() is what loads the converters the DSL-JSON annotation processor
        // generates at compile time; without it every type falls through to runtime analysis, and a
        // type the analyzer cannot handle fails at the first serialization rather than at startup.
        final DslJson<Object> dslJson = new DslJson<>(Settings.<Object>withRuntime().includeServiceLoader());
        customizers.forEach(customizer -> customizer.customize(dslJson));
        return dslJson;
    }

    /**
     * Registers a {@link DslJsonCustomizer} that installs the
     * framework's {@code @RestrictedField} read- and write-side
     * wrappers when both the registry and a security-context
     * accessor are present on the context. Backs off when the
     * application has not pulled in the security infrastructure or
     * has supplied its own customizer.
     *
     * @param  registry the registry of per-DTO field configurations
     * @param  accessor the security-context accessor
     * @return          the customizer
     */
    @Bean
    @ConditionalOnBean({
        RestrictedFieldRegistry.class, SecurityContextAccessor.class
    })
    @ConditionalOnMissingBean(name = "restrictedFieldDslJsonCustomizer")
    public DslJsonCustomizer restrictedFieldDslJsonCustomizer(
        final RestrictedFieldRegistry registry, final SecurityContextAccessor accessor) {

        return new RestrictedFieldDslJsonCustomizer(registry, accessor, MaskApplier::apply);
    }
}
