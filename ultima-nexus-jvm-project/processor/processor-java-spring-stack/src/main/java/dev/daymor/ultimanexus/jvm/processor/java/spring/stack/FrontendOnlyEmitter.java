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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.JavaFile;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ClientDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.projection.ProjectionConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryRequestRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.SourceStoreFileConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.webhook.WebhookSubscribableConfigReader;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the frontend-only artefacts for an entity carrying
 * {@code @GenerateClient} / {@code @GenerateFrontend} but no
 * {@code @GenerateStack}: the wire DTO records, the typed client, its typed
 * filter-request record, and the frontend views.
 *
 * <p>
 * This is the standalone frontend deployable of the multi-repo topology: a
 * frontend that reaches a remote backend over the typed client and shares nothing
 * with — and needs nothing from — a generated backend. The emitter therefore
 * writes only backend-free artefacts: it emits the DTO records without the domain
 * model or the MapStruct mappers (which reference backend types), and it validates
 * that the entity resolves to a client-bound frontend over a dedicated wire DTO
 * (SINGLE or SPLIT), reporting a build error otherwise so the guarantee cannot be
 * violated silently.
 * </p>
 *
 * {@snippet :
 *
 * new FrontendOnlyEmitter(environment, "proc.Name").emit(source, metadata, queryConfig, projectionConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    StackProcessor
 * @since  0.9.0
 */
final class FrontendOnlyEmitter {

    /** The annotation-processing environment used to write files and report errors. */
    private final SourceEnvironment environment;

    /** The canonical processor name embedded in {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a frontend-only emitter.
     *
     * @param environment   the host compiler services.
     * @param processorName the canonical processor name for {@code @Generated}.
     */
    FrontendOnlyEmitter(final SourceEnvironment environment, final String processorName) {

        this.environment = environment;
        this.processorName = processorName;
    }

    /**
     * Emits the frontend-only artefacts, or reports a build error and emits nothing
     * when the entity cannot yield a backend-free frontend.
     *
     * @param source           the frontend-only source entity.
     * @param metadata         the resolved entity metadata.
     * @param queryConfig      the resolved query configuration.
     * @param projectionConfig the resolved projection configuration.
     * @param historyConfig    the resolved history configuration; when the entity
     *                         publishes its trail, the client gains {@code history}
     *                         methods and a client-bound timeline is emitted.
     */
    void emit(
        final SourceType source, final EntityMetadata metadata, final QueryConfig queryConfig,
        final ProjectionConfig projectionConfig, final HistoryConfig historyConfig) {

        final AdapterPlan adapterPlan = metadata.adapterPlan();
        final ClientDirective clientDirective = adapterPlan.clientDirective();
        final FrontendDirective frontendDirective = adapterPlan.frontendDirective();

        if (!validate(source, metadata, clientDirective, frontendDirective)) {

            return;
        }
        final StoreFileConfigs storeFiles = SourceStoreFileConfigReader.readAll(source);
        new DtoArtefactWriter(processorName).writeRecordsOnly(environment, metadata, metadata.dtoContext().dtoConfig(),
            source);
        writeFilterRequestRecord(source, metadata, queryConfig);
        writeJavaFile(new TypedClientGenerator(metadata, processorName, clientDirective.service(),
            clientDirective.basePath(), queryConfig, projectionConfig,
            new ClientCapabilities(storeFiles, ExportConfig.disabled(), historyConfig,
                SourcePersonalDataConfigReader.read(source, environment),
                WebhookSubscribableConfigReader.resolve(source, environment)))
            .generate(), source);
        final List<JavaFile> frontendFiles = new ArrayList<>();
        final FrontendViewGenerator.LiveConfig liveConfig = new FrontendViewGenerator.LiveConfig(false,
            clientDirective.service(), clientResourceBase(clientDirective, metadata));
        // Uploads run on the server, through the typed client. A picture is fetched by the browser itself, from
        // this application's origin and with the session it holds here, so the rendition proxy serves it.
        new FrontendViewGenerator(metadata, processorName, frontendDirective,
            FrontendReadOnlyResolver.resolve(metadata, environment), ExportConfig.disabled(), liveConfig, storeFiles)
            .filteredBy(BackendFilterShapes.servableOn(queryConfig, metadata))
            .searchedThrough(environment)
            .appendTo(frontendFiles);
        final FrontendRenditionProxyGenerator proxy = new FrontendRenditionProxyGenerator(metadata, processorName,
            storeFiles, metadata.packageName() + FrontendViewGenerator.FRONTEND_SUBPACKAGE);

        if (proxy.applies()) {

            frontendFiles.add(proxy.generate());
        }

        if (historyConfig.enabled() && historyConfig.exposed()) {

            new FrontendHistoryViewGenerator(metadata, processorName, new FrontendBinding(metadata, frontendDirective),
                FrontendViewModel.of(metadata, FrontendReadOnlyResolver.resolve(metadata, environment)))
                .appendTo(frontendFiles, frontendDirective);
        }

        for (final JavaFile file: frontendFiles) {

            writeJavaFile(file, source);
        }
    }

    private static String clientResourceBase(final ClientDirective clientDirective, final EntityMetadata metadata) {

        if (clientDirective.basePath().isEmpty()) {

            return metadata.restPath();
        }
        return clientDirective.basePath();
    }

    private boolean validate(
        final SourceType source, final EntityMetadata metadata, final @Nullable ClientDirective clientDirective,
        final @Nullable FrontendDirective frontendDirective) {

        final String error = validationError(metadata, clientDirective, frontendDirective);

        if (error != null) {

            environment.error(error, source);
            return false;
        }
        return noRelationshipFields(source, metadata);
    }

    @Nullable
    private static String validationError(
        final EntityMetadata metadata, final @Nullable ClientDirective clientDirective,
        final @Nullable FrontendDirective frontendDirective) {

        final boolean missingAnnotation = clientDirective == null || frontendDirective == null;
        final boolean notClientBound = frontendDirective == null || !frontendDirective.isClientBound();
        String error = null;

        if (missingAnnotation) {

            error
                = "A frontend-only entity must carry both @GenerateClient and @GenerateFrontend(dataAccess = CLIENT). "
                    + "Add the missing annotation, or add @GenerateStack to generate the full backend stack.";
        } else if (notClientBound) {

            error = "A frontend-only entity (no @GenerateStack) must use @GenerateFrontend(dataAccess = CLIENT): a "
                + "service-bound frontend needs the in-process backend, which is not generated here.";
        } else if (metadata.naming().dtoTypology().isSame()) {

            error = "A frontend-only entity needs a dedicated wire DTO: add @GenerateDto(SPLIT) or "
                + "@GenerateDto(SINGLE). The unified default shape is the backend entity, absent frontend-only.";
        }
        return error;
    }

    // PMD reads the compiler-diagnostic error(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    private boolean noRelationshipFields(final SourceType source, final EntityMetadata metadata) {

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship()) {

                environment.error("A frontend-only entity cannot declare the relationship field '"
                    + property.fieldName()
                    + "': its wire DTO would reference the related backend type. Model the frontend-only entity "
                    + "with scalar, embeddable, enum, and value-object fields only.", source);
                return false;
            }
        }
        return true;
    }

    private void writeFilterRequestRecord(
        final SourceType source, final EntityMetadata metadata, final QueryConfig queryConfig) {

        final QueryConfig effective;

        if (queryConfig.enabled()) {

            effective = queryConfig;
        } else {

            effective = QueryConfig.countOnly(metadata.packageName(), metadata.entitySimpleName());
        }
        new QueryRequestRecordGenerator(effective, processorName).write(environment, source);
        writeAggregateRequestRecord(source, metadata, queryConfig);
    }

    // The typed client's aggregate takes the same allowlisted record the server binds, so it is written here by the
    // server's own rule: the client offers the operation exactly when that rule renders the record.
    private void writeAggregateRequestRecord(
        final SourceType source, final EntityMetadata metadata, final QueryConfig queryConfig) {

        final String name = DomainTypes.aggregateRequestOf(metadata).canonicalName();
        final String record = QueryRecordSourceRenderer.render(queryConfig, metadata, processorName).get(name);

        if (record != null) {

            environment.output().writeSource(name, record, source);
        }
    }

    private void writeJavaFile(final JavaFile javaFile, final SourceType source) {

        environment.output().write(javaFile, source);
    }
}
