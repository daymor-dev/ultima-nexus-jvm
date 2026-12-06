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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Writes an entity's multiplatform frontend, when the build asked for one.
 *
 * <p>
 * Like the multiplatform client, the generated screens are Kotlin compiled by
 * another toolchain, so they travel through {@link KmpOutput} to a directory
 * the build names rather than through the filer. Emission is opt-in three times
 * over: the entity must request a frontend, that frontend must select the
 * Compose renderer, and the build must have named a destination.
 * </p>
 *
 * <p>
 * The state holder, the screens, and the navigation graph are written together
 * because each references the ones beside it and none compiles alone. An
 * offline repository joins them when the entity asked for one, and the holder
 * is generated to read through it instead of calling the client directly.
 * </p>
 *
 * <p>
 * The theme travels with them, scaffolded once per application: the in-process
 * renderers read their brand from configuration, but these screens run on the
 * device where no property source exists, so their theme has to be Kotlin they
 * compile.
 * </p>
 *
 * <p>
 * The screens are emitted in two halves. The defaults are rewritten on every
 * build so they always match the entity; the screens the application calls are
 * scaffolded once and then belong to the user, so replacing the presentation is
 * done by editing that file rather than by suppressing part of the emission.
 * </p>
 *
 * {@snippet :
 * ComposeFrontendEmitter.emit(metadata, view, storeFiles, environment, themes, ClientCapabilities.none());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStateGenerator
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
final class ComposeFrontendEmitter {

    private ComposeFrontendEmitter() {

        // Not instantiable
    }

    /**
     * Writes the entity's multiplatform frontend when the build opted in.
     *
     * <p>
     * Two misconfigurations are diagnosed rather than left to surface as
     * unresolved references in another toolchain. Selecting the Compose
     * renderer without a client directive is an error — the generated screens
     * call the generated multiplatform client, which only a client directive
     * produces, so emitting would write files that name types that never
     * exist. Setting {@code offline} without the Compose renderer is a note:
     * the store applies to the renderer whose targets lose connectivity, so
     * the member silently does nothing, which its author should hear about.
     * </p>
     *
     * @param metadata     the entity the frontend is generated for.
     * @param view         the entity's resolved frontend view surface, or
     *                     {@code null} when it requests no frontend.
     * @param storeFiles   the entity's attachments; the screens draw the first
     *                     image rendition set as the record's picture, and list
     *                     and upload to every other attachment clients upload to.
     * @param environment  the host compiler services, or {@code null} when
     *                     unavailable.
     * @param themes       the round's theme collector, written once when the round ends.
     * @param capabilities what the entity's client offers; a bulk create is what the offline repository sends
     *                     queued creates through.
     */
    static void emit(
        final EntityMetadata metadata, final @Nullable FrontendViewModel view, final StoreFileConfigs storeFiles,
        final @Nullable SourceEnvironment environment, final ComposeThemeEmitter themes,
        final ClientCapabilities capabilities) {

        if (view == null || environment == null) {

            return;
        }
        noteWhenOfflineIsIgnored(metadata, view, environment);
        noteWhenScreensIsIgnored(metadata, view, environment);
        final KmpOutput output = KmpOutput.forOptions(environment.options());

        if (!view.rendersFor(FrontendViewModel.COMPOSE) || !output.isActive()) {

            return;
        }

        if (metadata.adapterPlan().clientDirective() == null) {

            reportMissingClient(metadata, environment);
            return;
        }

        emitStore(metadata, view, capabilities, output, themes);

        // A write-only repository has nothing to browse: no list, detail or form, and no store to read from.
        // screens = false is the application drawing its own, so only the state holder is written for it.
        if (!view.queueOnly()) {

            emitState(metadata, view, storeFiles, output);

            if (view.output().screens()) {

                emitScreens(metadata, view, storeFiles, output, environment, themes);
            }
        }
    }

    private static void emitStore(
        final EntityMetadata metadata, final FrontendViewModel view, final ClientCapabilities capabilities,
        final KmpOutput output, final ComposeThemeEmitter themes) {

        if (!view.offline()) {

            return;
        }
        ComposeStoreGenerator.Mode mode = ComposeStoreGenerator.Mode.SYNCED;

        if (view.queueOnly()) {

            mode = ComposeStoreGenerator.Mode.QUEUE_ONLY;
        }
        final ComposeStoreGenerator store = ComposeStoreGenerator.of(metadata, capabilities, mode);
        output.write(store.packageName(), store.fileName(), store.generate());
        themes.offlineDataEmitter()
            .note(metadata.packageName(), metadata.sourceTypeName().canonicalName(),
                ComposeOfflineDataGenerator.Entry.of(metadata.entitySimpleName(), store));
    }

    private static void emitState(
        final EntityMetadata metadata, final FrontendViewModel view, final StoreFileConfigs storeFiles,
        final KmpOutput output) {

        final ComposeStateGenerator state = new ComposeStateGenerator(metadata, view, storeFiles);
        output.write(state.packageName(), state.fileName(), state.generate());
    }

    private static void emitScreens(
        final EntityMetadata metadata, final FrontendViewModel view, final StoreFileConfigs storeFiles,
        final KmpOutput output, final SourceEnvironment environment, final ComposeThemeEmitter themes) {

        final ComposeScreenGenerator screen = new ComposeScreenGenerator(metadata, view, storeFiles);
        output.write(screen.packageName(), screen.fileName(), screen.generate());
        final ComposeScreenOwnerGenerator owned = new ComposeScreenOwnerGenerator(metadata, storeFiles);
        final String scaffold = owned.generate();

        if (output.writeOnce(owned.packageName(), owned.fileName(), scaffold).isEmpty()) {

            reportScaffoldDrift(metadata, owned, scaffold, output, environment);
        }
        final ComposeNavigationGenerator navigation = new ComposeNavigationGenerator(metadata, storeFiles);
        output.write(navigation.packageName(), navigation.fileName(), navigation.generate());
        // The theme is the application's, so it is noted here and written once at the end of the
        // round rather than beside each entity's screens.
        themes.note(metadata.packageName(), metadata.sourceTypeName().canonicalName());
        themes.shellEmitter()
            .noteScreens(new ComposeShellModel.Screens(metadata.packageName(), metadata.entitySimpleName(),
                view.offline(), view.offline() && new ComposeStateGenerator(metadata, view, storeFiles).reachesClient(),
                ComposeAttachments.of(metadata.entitySimpleName(), storeFiles).uploads()));
    }

    /**
     * Reports a scaffolded screen that predates a parameter the generated screens now take.
     *
     * <p>
     * The scaffold is written once and never regenerated, which is what lets a consumer restyle a
     * screen and keep the edit. The cost is that a file written before a capability existed can
     * never gain the parameters that capability added, so the feature is generated, mounted, and
     * silently unreachable -- every such parameter has a default, so nothing fails to compile.
     * </p>
     *
     * <p>
     * Overwriting would discard the consumer's edits, so the gap is reported instead, naming the
     * parameters to add. A note rather than a warning: the condition is pre-existing rather than
     * caused by the build being run, and a warning would fail a {@code -Werror} consumer for
     * something they did not do.
     * </p>
     *
     * @param metadata    the entity whose screens are scaffolded.
     * @param owned       the generator that would scaffold them.
     * @param scaffold    what it would write today.
     * @param output      where the existing file is read back from.
     * @param environment the host compiler services the note is reported through.
     */
    private static void reportScaffoldDrift(
        final EntityMetadata metadata, final ComposeScreenOwnerGenerator owned, final String scaffold,
        final KmpOutput output, final SourceEnvironment environment) {

        final String existing = output.read(owned.packageName(), owned.fileName()).orElse(null);

        if (existing == null) {

            return;
        }
        final List<String> missing = new ArrayList<>();

        for (final String parameter: ComposeScreenOwnerGenerator.scaffoldParameters()) {

            // Matched as a declaration rather than as a bare name: a leftover import or a comment
            // mentioning the parameter would otherwise read as though it were still wired.
            if (scaffold.contains(parameter + ": ") && !existing.contains(parameter + ": ")) {

                missing.add(parameter);
            }
        }

        if (missing.isEmpty()) {

            return;
        }
        final String entity = metadata.entitySimpleName();
        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.note(owned.fileName()
                + " was written before "
                + entity
                + " gained these screen parameters, and is never regenerated, so they cannot reach the "
                + "generated screens: "
                + String.join(", ", missing)
                + ". Add them to the detail screen in that file and pass them through, or delete the file to "
                + "have it scaffolded again.", source));
    }

    private static void reportMissingClient(final EntityMetadata metadata, final SourceEnvironment environment) {

        final String entity = metadata.entitySimpleName();
        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.error("@GenerateFrontend(backends = \"compose\") on "
                + entity
                + " requires @GenerateClient: the generated screens call the generated multiplatform client, "
                + "which only a client declaration produces. Add @GenerateClient to "
                + entity
                + ", or remove \"compose\" from the backends.", source));
    }

    private static void noteWhenOfflineIsIgnored(
        final EntityMetadata metadata, final FrontendViewModel view, final SourceEnvironment environment) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();

        if (directive == null || !directive.offline() || view.rendersFor(FrontendViewModel.COMPOSE)) {

            return;
        }
        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.note("@GenerateFrontend(offline = true) on "
                + metadata.entitySimpleName()
                + " has no effect: the offline store applies to the \"compose\" renderer, which is not "
                + "selected, and the in-process renderers run beside the server. Add \"compose\" to the "
                + "backends, or remove offline.", source));
    }

    private static void noteWhenScreensIsIgnored(
        final EntityMetadata metadata, final FrontendViewModel view, final SourceEnvironment environment) {

        final FrontendDirective directive = metadata.adapterPlan().frontendDirective();

        if (directive == null || directive.screens() || view.rendersFor(FrontendViewModel.COMPOSE)) {

            return;
        }
        environment.findType(metadata.sourceTypeName().canonicalName())
            .ifPresent(source -> environment.note("@GenerateFrontend(screens = false) on "
                + metadata.entitySimpleName()
                + " has no effect: it leaves out the screens of the \"compose\" renderer, which is not "
                + "selected. Add \"compose\" to the backends, or remove screens.", source));
    }
}
