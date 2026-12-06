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

import java.util.List;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * Emits the entity's screens as a file the user owns — scaffolded once, then
 * never touched again.
 *
 * <p>
 * Generated presentation has to be changeable, or the frontend is a demo rather
 * than something a team can ship. A file rewritten on every build cannot be
 * changed: the edit survives until the next compilation and then vanishes,
 * usually without anyone noticing. This generator writes the entity's screens
 * once and leaves them alone from then on, so the moment a user edits the file
 * it is theirs.
 * </p>
 *
 * <p>
 * What it scaffolds is a delegation: each screen forwards to the always-current
 * default in the {@code .generated} subpackage beside it. Until it is edited
 * the application therefore behaves exactly as if the defaults were called
 * directly, and it keeps tracking the entity. Replacing a body with a
 * hand-written composable changes that one screen and leaves the rest
 * delegating, which is what makes the two kinds coexist.
 * </p>
 *
 * <p>
 * Because the file stops being regenerated, an entity that gains a field after
 * the scaffold was written will show it in the default screens but not in a
 * body the user has replaced — the same trade every scaffold makes, and the
 * reason the delegation is what gets written rather than a copy of the default
 * bodies.
 * </p>
 *
 * {@snippet :
 * ComposeScreenOwnerGenerator generator = new ComposeScreenOwnerGenerator(metadata, storeFiles);
 *
 * output.writeOnce(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
public final class ComposeScreenOwnerGenerator {

    /** The whole scaffolded file: the three screens, each delegating to its default. */
    private static final String TEMPLATE = """
                                           package {package}

                                           import androidx.compose.runtime.Composable
                                           import androidx.compose.ui.Modifier
                                           {attachmentImports}import {package}.{generated}.Default{entity}DetailScreen
                                           import {package}.{generated}.Default{entity}FormScreen
                                           import {package}.{generated}.Default{entity}ListScreen
                                           import dev.daymor.ultimanexus.kmp.frontend.ViewerRoles

                                           /**
                                            * The `{entity}` list screen.
                                            *
                                            * This file is yours: it is written once and never regenerated, so an edit
                                            * here is kept. Replace the body with your own composable to change the
                                            * presentation — the state holder, and every behaviour it drives, is
                                            * unaffected.
                                            *
                                            * `onBack` is nullable and forwarded: a null renders no control, which is
                                            * right for a screen that is the host's start destination and has nowhere
                                            * to go back to.
                                            */
                                           @Composable
                                           public fun {entity}ListScreen(
                                               state: {entity}ScreenState,
                                               onOpen: (String) -> Unit = {},
                                               onCreate: () -> Unit = {},
                                               onBack: (() -> Unit)? = null,
                                               viewer: ViewerRoles = ViewerRoles.unrestricted(),
                                               modifier: Modifier = Modifier,
                                           ) {
                                               Default{entity}ListScreen(
                                                   state = state,
                                                   onOpen = onOpen,
                                                   onCreate = onCreate,
                                                   onBack = onBack,
                                                   viewer = viewer,
                                                   modifier = modifier,
                                               )
                                           }

                                           /**
                                            * The `{entity}` detail screen.
                                            *
                                            * This file is yours: it is written once and never regenerated, so an edit
                                            * here is kept.
                                            */
                                           @Composable
                                           public fun {entity}DetailScreen(
                                               state: {entity}ScreenState,
                                               id: String,
                                           {onEditParameter}{attachmentParameters}    onBack: () -> Unit = {},
                                               viewer: ViewerRoles = ViewerRoles.unrestricted(),
                                               modifier: Modifier = Modifier,
                                           ) {
                                               Default{entity}DetailScreen(
                                                   state = state,
                                                   id = id,
                                           {onEditArgument}{attachmentArguments}        onBack = onBack,
                                                   viewer = viewer,
                                                   modifier = modifier,
                                               )
                                           }

                                           /**
                                            * The `{entity}` form screen.
                                            *
                                            * This file is yours: it is written once and never regenerated, so an edit
                                            * here is kept.
                                            */
                                           @Composable
                                           public fun {entity}FormScreen(
                                               state: {entity}ScreenState,
                                           {formIdParameter}    onDone: () -> Unit = {},
                                               onBack: (() -> Unit)? = null,
                                           {formViewerParameter}    modifier: Modifier = Modifier,
                                           ) {
                                               Default{entity}FormScreen(
                                                   state = state,
                                           {formIdArgument}        onDone = onDone,
                                                   onBack = onBack,
                                           {formViewerArgument}        modifier = modifier,
                                               )
                                           }
                                           """;

    /** The detail screen's edit callback, for an entity exposing an update. */
    private static final String ON_EDIT_PARAMETER = "    onEdit: (String) -> Unit = {},\n";

    /** Forwards the edit callback to the default detail screen. */
    private static final String ON_EDIT_ARGUMENT = "        onEdit = onEdit,\n";

    /**
     * The attachment parameters, declared only when the entity stores files.
     *
     * <p>
     * Forwarded rather than defaulted away: the default screen gates its upload
     * action on a non-null picker, so an owner screen that accepted one and did
     * not pass it on would render an attachment list nothing could add to — and
     * this file is written once, so regeneration would not repair it.
     * </p>
     */
    private static final String ATTACHMENT_PARAMETERS = """
                                                            picker: FilePicker? = null,
                                                            onOpenFile: (KmpStoredFile) -> Unit = {},
                                                        """;

    /** The attachment arguments, forwarded only when the entity stores files. */
    private static final String ATTACHMENT_ARGUMENTS = """
                                                               picker = picker,
                                                               onOpenFile = onOpenFile,
                                                       """;

    /** The attachment imports the scaffolded detail screen's signature needs. */
    private static final String ATTACHMENT_IMPORTS = """
                                                     import dev.daymor.ultimanexus.kmp.client.KmpStoredFile
                                                     import dev.daymor.ultimanexus.kmp.frontend.FilePicker
                                                     """;

    /** The parameter naming how the platform asks for a file. */
    private static final String PICKER_PARAMETER = "picker";

    /** The parameter naming what opening an attachment does. */
    private static final String ON_OPEN_FILE_PARAMETER = "onOpenFile";

    /** The form screen's record identity, for an entity exposing an update. */
    private static final String FORM_ID_PARAMETER = "    id: String? = null,\n";

    /** Forwards the record identity to the default form screen. */
    private static final String FORM_ID_ARGUMENT = "        id = id,\n";

    /** The entity the screens are scaffolded for. */
    private final EntityMetadata metadata;

    /** Whether the screens list attachments, which decides the attachment parameters forwarded. */
    private final boolean stores;

    /**
     * Creates a generator for an entity's user-owned screens.
     *
     * @param metadata   the entity the screens are scaffolded for.
     * @param storeFiles the entity's attachments; the attachment parameters are forwarded only when the
     *                   screens list one.
     */
    public ComposeScreenOwnerGenerator(final EntityMetadata metadata, final StoreFileConfigs storeFiles) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.stores = ComposeAttachments.of(metadata.entitySimpleName(), storeFiles).uploads();
    }

    /**
     * Every parameter the scaffold may declare on a screen, for a drift check to compare against.
     *
     * <p>
     * Named here rather than at the call site so the two cannot disagree: this class decides what
     * the scaffold contains, so it is the one place that knows what an older scaffold might lack.
     * A parameter added below joins the check automatically.
     * </p>
     *
     * @return the parameter names, in the order they are declared.
     */
    public static List<String> scaffoldParameters() {

        return List.of(PICKER_PARAMETER, ON_OPEN_FILE_PARAMETER);
    }

    /**
     * Returns the package the scaffolded screens are emitted into.
     *
     * @return the multiplatform frontend package.
     */
    public String packageName() {

        return metadata.packageName() + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
    }

    /**
     * Returns the scaffolded file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return metadata.entitySimpleName() + ComposeScreenGenerator.SCREEN_SUFFIX + ".kt";
    }

    /**
     * Renders the delegating screens.
     *
     * <p>
     * The edit and form-identity parameters appear only when the entity exposes
     * an update, matching the default screens exactly — a delegation whose
     * signature differed from what it forwards to would not compile.
     * </p>
     *
     * @return the scaffolded Kotlin source.
     */
    public String generate() {

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        final boolean editable = metadata.operations().hasUpdateById();

        return TEMPLATE.replace("{onEditParameter}", GeneratedFragments.onlyIf(editable, ON_EDIT_PARAMETER))
            .replace("{onEditArgument}", GeneratedFragments.onlyIf(editable, ON_EDIT_ARGUMENT))
            .replace("{attachmentParameters}", GeneratedFragments.onlyIf(stores, ATTACHMENT_PARAMETERS))
            .replace("{attachmentArguments}", GeneratedFragments.onlyIf(stores, ATTACHMENT_ARGUMENTS))
            .replace("{attachmentImports}", GeneratedFragments.onlyIf(stores, ATTACHMENT_IMPORTS))
            .replace("{formIdParameter}", GeneratedFragments.onlyIf(editable, FORM_ID_PARAMETER))
            .replace("{formIdArgument}", GeneratedFragments.onlyIf(editable, FORM_ID_ARGUMENT))
            .replace("{formViewerParameter}", ComposeOwnership.formViewerParameter(metadata))
            .replace("{formViewerArgument}", ComposeOwnership.formViewerArgument(metadata))
            .replace("{generated}", ComposeScreenGenerator.GENERATED_SUBPACKAGE.substring(1))
            .replace("{package}", packageName())
            .replace("{entity}", metadata.entitySimpleName());
    }
}
