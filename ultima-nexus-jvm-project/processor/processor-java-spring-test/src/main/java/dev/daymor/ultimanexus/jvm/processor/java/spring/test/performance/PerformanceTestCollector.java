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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Collects the JMH benchmark tiers for one entity.
 *
 * <p>
 * A benchmark boots the application and drives it over real HTTP, which is
 * the same wire whether the entity's REST surface is the blocking MVC
 * controller or the non-blocking WebFlux one — so both are benchmarked.
 * </p>
 *
 * {@snippet :
 * List<JavaFile> files = new ArrayList<>();
 * PerformanceTestCollector.collect(files, metadata, queryConfig, config, flags, context);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class PerformanceTestCollector {

    private PerformanceTestCollector() {

        // Not instantiable
    }

    /**
     * Adds every applicable benchmark suite to {@code files}.
     *
     * @param files            the accumulating file list
     * @param metadata         the resolved entity metadata
     * @param queryConfig      the resolved query block
     * @param config           the resolved test configuration
     * @param flags            the resolved controller-surface flags
     * @param processorName    the processor name stamped into {@code @Generated}
     * @param environment      the source environment
     * @param securityRoles    the resolved roles, deciding how the benchmarks authenticate
     * @param applicationClass the bootable application class, or {@code null}
     */
    @SuppressWarnings("checkstyle:ParameterNumber")
    public static void collect(
        final List<JavaFile> files, final EntityMetadata metadata, final QueryConfig queryConfig,
        final GenerateTestsConfig config, final ControllerSurfaceFlags flags, final String processorName,
        final SourceEnvironment environment, final SecurityRolesResolver.SecurityRoles securityRoles,
        final @Nullable ClassName applicationClass) {

        if (!config.performance() || !hasBenchmarkableInput(metadata.adapterPlan())) {

            return;
        }
        addIfNonNull(files, EntityPerformanceTestEmitter.emit(metadata, flags, queryConfig, processorName,
            config.profile(), environment, securityRoles, applicationClass));
        addIfNonNull(files, ActionPerformanceTestEmitter.emit(metadata, flags, processorName, config.profile(),
            securityRoles, applicationClass));
    }

    // A benchmark drives the application over real HTTP, which is the same wire for a blocking
    // controller and a reactive one, so either REST surface can be measured.
    static boolean hasBenchmarkableInput(final AdapterPlan adapterPlan) {

        return adapterPlan.hasRestInput() || adapterPlan.hasReactiveRestInput();
    }

    private static void addIfNonNull(final List<JavaFile> files, final @Nullable JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
