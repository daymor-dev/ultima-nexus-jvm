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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.security;

import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;

import com.dslplatform.json.DslJson;
import com.dslplatform.json.JsonReader;
import com.dslplatform.json.JsonWriter;

import dev.daymor.ultimanexus.jvm.annotation.MaskFunction;
import dev.daymor.ultimanexus.jvm.application.contract.security.EnumerableRestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RestrictedFieldRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.RuntimeRestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;

/**
 * {@link DslJsonCustomizer} that installs the framework's
 * {@code @RestrictedField} read- and write-side wrappers around
 * every DTO class registered in the
 * {@link EnumerableRestrictedFieldRegistry}.
 *
 * <p>
 * For each DTO class the registry knows about, the customizer asks
 * the {@link DslJson} engine to resolve its default runtime writer
 * and reader, then registers a
 * {@link RestrictedFieldWriteObject} and a
 * {@link RestrictedFieldReadObject} that delegate to the captured
 * originals. The wrappers consult
 * {@link SecurityContextAccessor#hasRole(String)} on every call,
 * apply the per-field {@link dev.daymor.ultimanexus.jvm.annotation.MaskStrategy} on unauthorized reads,
 * and throw
 * {@link dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException}
 * on unauthorized writes (the framework's web-exception handler
 * maps that to HTTP 403).
 * </p>
 *
 * <p>
 * Wiring happens once at startup. The wrappers hold the captured
 * delegate references, so per-call cost is the cost of the
 * underlying converter plus one map round-trip when the DTO has
 * any restricted property AND the principal is unauthorised for at
 * least one of them — unrestricted DTOs and authorised principals
 * pay no extra cost beyond the delegate call.
 * </p>
 *
 * <p>
 * Applications whose {@link RestrictedFieldRegistry} bean does not
 * implement {@link EnumerableRestrictedFieldRegistry} get a clean
 * no-op customise: the DSL-JSON path silently skips installation.
 * The framework's default registry implements
 * {@link EnumerableRestrictedFieldRegistry}, so the default Spring
 * Boot wiring picks up the wrappers automatically.
 * </p>
 *
 * {@snippet :
 *
 * DslJsonCustomizer customizer = new RestrictedFieldDslJsonCustomizer(registry, accessor, MaskApplier::apply);
 *
 * customizer.customize(dslJson);
 * }
 *
 * @author Malcolm Rozé
 * @see    EnumerableRestrictedFieldRegistry
 * @see    SecurityContextAccessor
 * @see    RestrictedFieldWriteObject
 * @see    RestrictedFieldReadObject
 * @since  0.9.0
 */
public final class RestrictedFieldDslJsonCustomizer implements DslJsonCustomizer {

    /** Source of every restricted-DTO entry to wrap. */
    private final RestrictedFieldRegistry registry;

    /** Resolves the current principal's role set on every call. */
    private final SecurityContextAccessor accessor;

    /** Applies the per-field {@code MaskStrategy} to unauthorized reads. */
    private final BiFunction<String, MaskFunction, String> maskApplier;

    /**
     * Constructs a new customizer.
     *
     * @param registry    the registry of per-DTO field configurations
     * @param accessor    the security-context accessor consulted for
     *                    {@code hasRole} on every call
     * @param maskApplier the function applied to unauthorized reads;
     *                    typically {@code MaskApplier::apply}
     */
    public RestrictedFieldDslJsonCustomizer(
        final RestrictedFieldRegistry registry, final SecurityContextAccessor accessor,
        final BiFunction<String, MaskFunction, String> maskApplier) {

        this.registry = Objects.requireNonNull(registry, "registry");
        this.accessor = Objects.requireNonNull(accessor, "accessor");
        this.maskApplier = Objects.requireNonNull(maskApplier, "maskApplier");
    }

    @Override
    public void customize(final DslJson<Object> dslJson) {

        if (!(registry instanceof final EnumerableRestrictedFieldRegistry enumerable)) {

            return;
        }

        for (final Map.Entry<Class<?>, Map<String, RuntimeRestrictedFieldConfig>> entry: enumerable.allEntries()) {

            installWrappers(dslJson, entry.getKey(), entry.getValue());
        }
    }

    private <T> void installWrappers(
        final DslJson<Object> dslJson, final Class<T> dtoType, final Map<String, RuntimeRestrictedFieldConfig> config) {

        if (config.isEmpty()) {

            return;
        }

        final JsonWriter.WriteObject<T> originalWriter = dslJson.tryFindWriter(dtoType);
        final JsonReader.ReadObject<T> originalReader = dslJson.tryFindReader(dtoType);

        if (originalWriter != null) {

            dslJson.registerWriter(dtoType,
                new RestrictedFieldWriteObject<>(dslJson, originalWriter, config, accessor, maskApplier));
        }

        if (originalReader != null) {

            dslJson.registerReader(dtoType, new RestrictedFieldReadObject<>(dslJson, originalReader, config, accessor));
        }
    }
}
