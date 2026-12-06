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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Collects the single-layer slice tiers for one entity.
 *
 * <p>
 * Each slice loads exactly one layer against its real framework support, so
 * a slice is emitted only where that layer is actually generated: the
 * persistence slice needs a Spring Data repository, and the controller
 * slices need a REST controller.
 * </p>
 *
 * {@snippet :
 * List<JavaFile> files = new ArrayList<>();
 * IntegrationTestCollector.collect(files, element, metadata, queryConfig, config, flags, keyShapes, name);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class IntegrationTestCollector {

    private IntegrationTestCollector() {

        // Not instantiable
    }

    /**
     * Adds every applicable slice suite to {@code files}.
     *
     * @param files          the accumulating file list
     * @param element        the entity declaration
     * @param metadata       the resolved entity metadata
     * @param queryConfig    the resolved query block
     * @param config         the resolved test configuration
     * @param flags          the resolved controller-surface flags
     * @param persistenceKey the persistence-layer composite key, or {@code null}
     * @param processorName  the processor name stamped into {@code @Generated}
     */
    @SuppressWarnings("checkstyle:ParameterNumber")
    public static void collect(
        final List<JavaFile> files, final SourceType element, final EntityMetadata metadata,
        final QueryConfig queryConfig, final GenerateTestsConfig config, final ControllerSurfaceFlags flags,
        final @Nullable CompositeKeyTestInfo persistenceKey, final String processorName) {

        if (!config.integration()) {

            return;
        }

        if (flags.hasAnyRepositoryOperation()) {

            // The persistence slice is a @DataJpaTest that autowires the generated Spring Data
            // repository, so it applies only where one is generated. A store-free entity fulfils its
            // writes through an AI model, an HTTP client or a message producer and owns no table; a
            // jOOQ, Spring Data JDBC or R2DBC entity owns a table but reaches it through a generated
            // output port over a DSLContext, an aggregate template or a reactive client, not a
            // repository. The controller slice mocks the
            // service and stays valid either way.
            if (metadata.adapterPlan().hasJpaOutput()) {

                addIfNonNull(files, RepositoryIntegrationTestEmitter.emit(metadata, flags, processorName,
                    config.profile(), queryConfig, persistenceKey));
                addIfNonNull(files,
                    ServiceIntegrationTestEmitter.emit(metadata, flags, processorName, config.profile()));
            }

            // The controller slice is a @WebMvcTest of the generated REST controller, so it applies only
            // where one is generated. A message-driven entity replaces its controller with message
            // consumers, so no controller slice exists to test.
            if (drivenOverHttp(metadata)) {

                addIfNonNull(files,
                    MvcControllerSliceTestEmitter.emit(metadata, flags, processorName, config.profile()));
            }
        }

        if (flags.writes().hasAction()) {

            addIfNonNull(files,
                ActionControllerSliceTestEmitter.emit(element, metadata, flags, processorName, config.profile()));
        }
        addIfNonNull(files,
            AggregateControllerSliceTestEmitter.emit(element, metadata, flags, processorName, config.profile()));

        if (metadata.adapterPlan().hasReactiveRestInput()) {

            // The controller that serves a lifecycle transition, which the action controller leaves out.
            addIfNonNull(files,
                ReactiveTransitionsControllerSliceTestEmitter.emit(metadata, processorName, config.profile()));
        }
    }

    private static boolean drivenOverHttp(final EntityMetadata metadata) {

        return metadata.adapterPlan().hasRestInput() || metadata.adapterPlan().hasReactiveRestInput();
    }

    private static void addIfNonNull(final List<JavaFile> files, final @Nullable JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
