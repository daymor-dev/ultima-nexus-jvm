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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendReadOnlyFields;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Collects the frontend test tiers for one entity.
 *
 * <p>
 * The three frontend suites share a single resolved view model, so they are
 * gathered together rather than through the per-tier routing the backend
 * suites use: resolving the view once is what keeps the rendered field set
 * consistent across the logic, render, and fullstack tiers.
 * </p>
 *
 * {@snippet :
 * List<JavaFile> files = new ArrayList<>();
 * FrontendTestCollector.collect(files, element, metadata, config, processorName, roundTypes, tablesPackage);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendTestCollector {

    private FrontendTestCollector() {

        // Not instantiable
    }

    /**
     * Adds every applicable frontend suite to {@code files}.
     *
     * @param files         the accumulating file list
     * @param element       the entity declaration
     * @param metadata      the resolved entity metadata
     * @param config        the resolved test configuration
     * @param processorName the processor name stamped into {@code @Generated}
     * @param roundTypes    the round's declarations, used to detect a
     *                      hand-written route claiming a generated view's path
     * @param securityRoles the entity's resolved roles, carrying how the
     *                      application authenticates and resolves the tenant
     * @param tablesPackage the package holding the jOOQ code generator's
     *                      {@code Tables} class, which a jOOQ entity's
     *                      full-stack suite deletes its rows through
     */
    @SuppressWarnings("checkstyle:ParameterNumber")
    public static void collect(
        final List<JavaFile> files, final SourceType element, final EntityMetadata metadata,
        final GenerateTestsConfig config, final String processorName, final List<? extends SourceType> roundTypes,
        final SecurityRolesResolver.SecurityRoles securityRoles, final String tablesPackage) {

        if (!config.anyFrontend() || !metadata.adapterPlan().hasFrontend()) {

            return;
        }
        final FrontendViewModel view = FrontendViewModel.of(metadata, FrontendReadOnlyFields.of(element));

        if (view == null) {

            return;
        }

        if (config.frontendLogic()) {

            addIfNonNull(files, FrontendLogicUnitTestEmitter.emit(metadata, view, processorName, config.profile()));
        }

        if (config.frontendRender()) {

            addIfNonNull(files,
                FrontendRenderTestEmitter.emit(metadata, view, processorName, config.profile(), roundTypes));
        }

        if (config.frontendFullstack() && rendersServerSide(metadata)) {

            addIfNonNull(files, FrontendFunctionalTestEmitter.emit(metadata, view, processorName, config.profile(),
                securityRoles, SourceStoreFileConfigReader.readAll(element), tablesPackage));
        }
    }

    // The full-stack suite drives the application's own rendered pages over HTTP, so it only means
    // something when a server-side renderer is actually selected. An entity naming only a client
    // backend — a Compose or other out-of-process UI — has no page to request, and the emitted suite
    // would demand a servlet context the application does not have.
    private static boolean rendersServerSide(final EntityMetadata metadata) {

        final @Nullable FrontendDirective directive = metadata.adapterPlan().frontendDirective();
        return directive != null
            && (directive.emitsFor(FrontendViewModel.VAADIN) || directive.emitsFor(FrontendViewModel.HTMX));
    }

    private static void addIfNonNull(final List<JavaFile> files, final @Nullable JavaFile file) {

        if (file != null) {

            files.add(file);
        }
    }
}
