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
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

/**
 * Emits an entity's Compose Multiplatform list, detail and form screens — the
 * presentation half of the generated multiplatform frontend.
 *
 * <p>
 * The screens read the state holder generated beside them and call back into
 * it; they hold no state and reach no client themselves. That is what makes
 * them replaceable: a consumer who wants a different look rewrites the body of
 * the screen {@link ComposeScreenOwnerGenerator} scaffolds, and every behaviour
 * — loading, error reporting, form editing, validation, submission — keeps
 * working unchanged. Only the classic-CRUD default is generated; richer
 * presentation is hand-written.
 * </p>
 *
 * <p>
 * These defaults are emitted into a {@code .generated} subpackage and rewritten
 * on every build, so they always match the entity. The screens the application
 * actually calls sit one package above and delegate here until a user edits
 * them.
 * </p>
 *
 * <p>
 * Navigation is a callback, never a call: a screen is handed {@code onOpen} /
 * {@code onBack} / {@code onDone} rather than a controller, so it stays usable
 * outside the generated graph — embedded in a pane, driven by a test, or hosted
 * by a hand-written shell.
 * </p>
 *
 * {@snippet :
 * ComposeScreenGenerator generator = new ComposeScreenGenerator(metadata, view);
 *
 * output.write(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStateGenerator
 * @since  0.9.0
 */
public final class ComposeScreenGenerator {

    /** Suffix of the generated screen file. */
    public static final String SCREEN_SUFFIX = "Screens";

    /**
     * The subpackage the always-regenerated default screens are emitted into.
     *
     * <p>
     * The defaults sit one package below the screens a user owns so that both
     * can declare the same function names: regeneration replaces this package
     * wholesale, while the file above it is written once and then belongs to
     * the user.
     * </p>
     */
    public static final String GENERATED_SUBPACKAGE = ".generated";

    /** Prefix distinguishing a default screen from the user-owned one delegating to it. */
    public static final String DEFAULT_PREFIX = "Default";

    /** The title placeholder the list header and a step heading both carry. */
    private static final String TITLE_KEY = "{title}";

    /** The placeholder the write-restricted affordances gate on. */
    private static final String WRITE_ROLES_KEY = "{writeRoles}";

    /** The placeholder the delete affordance gates on. */
    private static final String DELETE_ROLES_KEY = "{deleteRoles}";

    /** The file header: package declaration and the Compose imports every screen uses. */
    private static final String HEADER_TEMPLATE = """
                                                  package {package}

                                                  import androidx.compose.foundation.background
                                                  import androidx.compose.foundation.clickable
                                                  import androidx.compose.foundation.layout.Arrangement
                                                  import androidx.compose.foundation.layout.Box
                                                  import androidx.compose.foundation.layout.Column
                                                  import androidx.compose.foundation.layout.Row
                                                  import androidx.compose.foundation.layout.fillMaxSize
                                                  import androidx.compose.foundation.layout.fillMaxWidth
                                                  import androidx.compose.foundation.layout.padding
                                                  import androidx.compose.foundation.lazy.LazyColumn
                                                  import androidx.compose.foundation.lazy.items
                                                  import androidx.compose.foundation.rememberScrollState
                                                  import androidx.compose.foundation.verticalScroll
                                                  import androidx.compose.material3.Button
                                                  {layoutImports}import androidx.compose.material3.Checkbox
                                                  import androidx.compose.material3.CircularProgressIndicator
                                                  import androidx.compose.material3.ExperimentalMaterial3Api
                                                  import androidx.compose.material3.ExtendedFloatingActionButton
                                                  import androidx.compose.material3.Icon
                                                  import androidx.compose.material3.IconButton
                                                  import androidx.compose.material3.MaterialTheme
                                                  import androidx.compose.material3.OutlinedTextField
                                                  import androidx.compose.material3.Scaffold
                                                  import androidx.compose.material3.Text
                                                  import androidx.compose.material3.TextButton
                                                  import androidx.compose.material3.TopAppBar
                                                  import androidx.compose.runtime.Composable
                                                  import androidx.compose.runtime.LaunchedEffect
                                                  import androidx.compose.runtime.collectAsState
                                                  import androidx.compose.runtime.getValue
                                                  {stepImports}{keyboardImports}import androidx.compose.ui.Alignment
                                                  import androidx.compose.ui.Modifier
                                                  import androidx.compose.ui.unit.dp
                                                  import {owner}.{entity}ScreenState
                                                  import {runtime}.LoadState
                                                  import {runtime}.UiIcons
                                                  import {runtime}.UiText
                                                  import {runtime}.ViewerRoles
                                                  import {runtime}.pointerCursor
                                                  import {runtime}.uiText{syncStateImport}

                                                  """;

    /** The list screen: the collection, with an entry point into detail and into the form. */
    private static final String LIST_TEMPLATE
        = """
          /**
           * The `{entity}` list screen.
           *
           * Do not edit; regenerated on every build. Change the presentation in the
           * `{entity}Screens.kt` beside this package, which is yours to edit.
           */
          @OptIn(ExperimentalMaterial3Api::class)
          @Composable
          public fun Default{entity}ListScreen(
              state: {entity}ScreenState,
              onOpen: (String) -> Unit = {},
              onCreate: () -> Unit = {},
              onBack: (() -> Unit)? = null,
              viewer: ViewerRoles = ViewerRoles.unrestricted(),
              topBar: (@Composable () -> Unit)? = {
                  ScreenTopBar(title = uiText("{titleKey}", "{title}"), onBack = onBack)
              },
              modifier: Modifier = Modifier,
          ) {
              val current by state.state.collectAsState()

              LaunchedEffect(Unit) { {onAppear} }
          {filterOptions}
              Scaffold(
                  modifier = modifier.fillMaxSize(),
                  topBar = { topBar?.invoke() },
                  floatingActionButton = {
                      if (viewer.canPerform({writeRoles})) {
                          ExtendedFloatingActionButton(
                              onClick = onCreate,
                              modifier = Modifier.pointerCursor(),
                              content = { Text(text = uiText(UiText.NEW)) },
                          )
                      }
                  },
              ) { padding ->
                  Column(modifier = Modifier.fillMaxSize().padding(padding)) {
          {syncBanner}{filterControl}
                      when (val load = current.load) {
                          is LoadState.Loading -> LoadingState()
                          is LoadState.Failed -> MessageState(text = load.message())
                          is LoadState.Idle -> if (current.items.isEmpty()) {
                              MessageState(text = uiText(UiText.EMPTY))
                          } else {
                              LazyColumn(modifier = Modifier.fillMaxSize()) {
                                  items(current.items) { item ->
          {row}                        }
                              }
                          }
                      }
                  }
              }
          }
          """;

    /**
     * The failed-sync banner, emitted only on an offline list.
     * A failure that is carried into state and never rendered reads on screen as an empty
     * library, so the one case the user can act on is the one case that must not be silent.
     */
    private static final String SYNC_BANNER
        = """
                      (current.sync as? SyncState.Failed)?.let { failure ->
                          Row(
                              modifier = Modifier
                                  .fillMaxWidth()
                                  .background(MaterialTheme.colorScheme.errorContainer)
                                  .padding(horizontal = 16.dp, vertical = 8.dp),
                              verticalAlignment = Alignment.CenterVertically,
                          ) {
                              Text(
                                  modifier = Modifier.weight(1f),
                                  text = failure.message(),
                                  style = MaterialTheme.typography.bodySmall,
                                  color = MaterialTheme.colorScheme.onErrorContainer,
                              )
                              if (failure.failure.retryable) {
                                  TextButton(onClick = { state.sync() }, modifier = Modifier.pointerCursor()) {
                                      Text(text = uiText(UiText.TRY_AGAIN))
                                  }
                              }
                          }
                      }
          """;

    /** The store import only the failed-sync banner needs, in the framework's import group. */
    private static final String SYNC_STATE_IMPORT = "\nimport {store}.SyncState";

    /** The detail screen: one record, loaded on entry, with the actions the entity exposes. */
    private static final String DETAIL_TEMPLATE
        = """
          /**
           * The `{entity}` detail screen.
           *
           * Do not edit; regenerated on every build. Change the presentation in the
           * `{entity}Screens.kt` beside this package, which is yours to edit.
           */
          @OptIn(ExperimentalMaterial3Api::class)
          @Composable
          public fun Default{entity}DetailScreen(
              state: {entity}ScreenState,
              id: String,
          {onEditParameter}{attachmentParameters}    onBack: () -> Unit = {},
              viewer: ViewerRoles = ViewerRoles.unrestricted(),
              topBar: (@Composable () -> Unit)? = {
                  ScreenTopBar(
                      title = uiText("{titleKey}", "{title}"),
                      onBack = { state.clearSelection(); onBack() },
                  )
              },
              modifier: Modifier = Modifier,
          ) {
              val current by state.state.collectAsState()

              LaunchedEffect(id) { state.select(id) }
          {loadFilesEffect}
              Scaffold(
                  modifier = modifier.fillMaxSize(),
                  topBar = { topBar?.invoke() },
              ) { padding ->
                  Column(
                      modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
                      verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                      when (val load = current.load) {
                          is LoadState.Loading -> LoadingState()
                          is LoadState.Failed -> MessageState(text = load.message())
                          is LoadState.Idle -> current.selected?.let { item ->
          {detailRows}            }
                      }

          {imageSection}{attachments}
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          {detailActions}        }
                  }
              }
          }
          """;

    /** The detail screen's edit action, emitted only when the entity exposes an update. */
    private static final String EDIT_ACTION
        = """
                          if (viewer.canPerform({writeRoles}){ownedGate}) {
                              TextButton(onClick = { onEdit(id) }, modifier = Modifier.pointerCursor()) {
                                  Text(text = uiText(UiText.EDIT))
                              }
                          }
          """;

    /** The detail screen's delete action, emitted only when the entity exposes a delete. */
    private static final String DELETE_ACTION
        = """
                          if (viewer.canPerform({deleteRoles}){ownedGate}) {
                              TextButton(
                                  onClick = { state.delete(id); state.clearSelection(); onBack() },
                                  modifier = Modifier.pointerCursor(),
                              ) {
                                  Text(text = uiText(UiText.DELETE))
                              }
                          }
          """;

    /** The detail screen's edit callback, emitted only when the entity exposes an update. */
    private static final String ON_EDIT_PARAMETER = "    onEdit: (String) -> Unit = {},\n";

    /** The form screen: the editable fields, their errors, and the submit action. */
    private static final String FORM_TEMPLATE
        = """
          /**
           * The `{entity}` create-and-edit form.
           *
           * Do not edit; regenerated on every build. Change the presentation in the
           * `{entity}Screens.kt` beside this package, which is yours to edit.
           */
          @OptIn(ExperimentalMaterial3Api::class)
          @Composable
          public fun Default{entity}FormScreen(
              state: {entity}ScreenState,
          {formIdParameter}    onDone: () -> Unit = {},
              onBack: (() -> Unit)? = null,
          {formViewerParameter}    topBar: (@Composable () -> Unit)? = {
                  ScreenTopBar(title = uiText("{titleKey}", "{title}"), onBack = onBack)
              },
              modifier: Modifier = Modifier,
          ) {
              val current by state.state.collectAsState()
              val form = current.form
          {pickerOptions}{formEditEffect}
              Scaffold(
                  modifier = modifier.fillMaxSize(),
                  topBar = { topBar?.invoke() },
              ) { padding ->
                  Column(
                      modifier = Modifier
                          .fillMaxSize()
                          .padding(padding)
                          .padding(16.dp)
                          .verticalScroll(rememberScrollState()),
                      verticalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
          {inputs}{sharingChoice}
                      if (current.load is LoadState.Failed) {
                          MessageState(text = (current.load as LoadState.Failed).message())
                      }

          {save}{childrenEditors}
                  }
              }
          }
          """;

    /** The form screen's record parameter, emitted only when the entity exposes an update. */
    private static final String FORM_ID_PARAMETER = "    id: String? = null,\n";

    /** Seeds the form from the record being edited, emitted only when the entity exposes an update. */
    private static final String FORM_EDIT_EFFECT = "\n    LaunchedEffect(id) { id?.let(state::edit) }\n";

    /** One read-only row per displayed field on the detail screen. */
    private static final String DETAIL_ROW_TEMPLATE
        = """
                          Column {
                              Text(text = uiText("{labelKey}", "{label}"), style = MaterialTheme.typography.labelSmall)
                              Text(text = {display}, style = MaterialTheme.typography.bodyLarge)
                          }
          """;

    /** A text or numeric input, with the field's error underneath when it has one. */
    private static final String TEXT_INPUT_TEMPLATE
        = """
                  OutlinedTextField(
                      value = form.{field},
                      onValueChange = { state.edit{capitalized}(it) },
                      label = { Text(text = uiText("{labelKey}", "{label}"){requiredMark}) },
                      isError = form.errors.containsKey("{field}"),
          {keyboard}            modifier = Modifier.fillMaxWidth(),
                  )
                      form.errors["{field}"]?.let { error ->
                          Text(
                              text = uiText(error.message),
                              style = MaterialTheme.typography.bodySmall,
                              color = MaterialTheme.colorScheme.error,
                          )
                      }
          """;

    /**
     * A dropdown over the related entity's records, for a to-one relationship.
     *
     * <p>
     * A relationship cannot be a text box: the value is another record's identity, so the control is
     * a choice between the records that exist. The options are loaded through the related entity's
     * own state, which is what makes the picker show names rather than identifiers — the form still
     * submits the id.
     * </p>
     *
     * <p>
     * Read-only and not editable by hand, because an identifier typed by a person is a lookup that
     * will usually fail; clearing is offered as an explicit option instead, so an optional
     * relationship can be unset.
     * </p>
     *
     * <p>
     * Where loading the options stands is shown beneath the control, because an empty dropdown reads
     * as "there are no records" whether the load is still running, failed, or genuinely found none.
     * A retry is offered only for a failure that retrying could fix.
     * </p>
     */
    private static final String PICKER_TEMPLATE
        = """
                  var {field}Expanded by remember { mutableStateOf(false) }
                  ExposedDropdownMenuBox(
                      expanded = {field}Expanded,
                      onExpandedChange = { {field}Expanded = it },
                      modifier = Modifier.fillMaxWidth(),
                  ) {
                      OutlinedTextField(
                          value = {field}Options.options
                              .firstOrNull { option -> option.id == form.{field} }?.label ?: "",
                          onValueChange = {},
                          readOnly = true,
                          label = { Text(text = uiText("{labelKey}", "{label}"){requiredMark}) },
                          isError = form.errors.containsKey("{field}"),
                          trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = {field}Expanded) },
                          modifier = Modifier
                              .fillMaxWidth()
                              .pointerCursor(overrideDescendants = true)
                              .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                      )
                      ExposedDropdownMenu(expanded = {field}Expanded, onDismissRequest = { {field}Expanded = false }) {
                          DropdownMenuItem(
                              text = { Text(text = uiText("picker.none", "None")) },
                              onClick = {
                                  state.edit{capitalized}("")
                                  {field}Expanded = false
                              },
                              modifier = Modifier.pointerCursor(),
                          )
                          {field}Options.options.forEach { option ->
                              DropdownMenuItem(
                                  text = { Text(text = option.label) },
                                  onClick = {
                                      state.edit{capitalized}(option.id)
                                      {field}Expanded = false
                                  },
                                  modifier = Modifier.pointerCursor(),
                              )
                          }
                      }
                  }
                      when (val load = {field}Options.load) {
                          is LoadState.Loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                          is LoadState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                              Text(
                                  modifier = Modifier.weight(1f),
                                  text = load.message(),
                                  style = MaterialTheme.typography.bodySmall,
                                  color = MaterialTheme.colorScheme.error,
                              )
                              if (load.failure.retryable) {
                                  TextButton(
                                      onClick = { state.load{capitalized}Options() },
                                      modifier = Modifier.pointerCursor(),
                                  ) {
                                      Text(text = uiText(UiText.TRY_AGAIN))
                                  }
                              }
                          }
                          is LoadState.Idle -> Unit
                      }
                      form.errors["{field}"]?.let { error ->
                          Text(
                              text = uiText(error.message),
                              style = MaterialTheme.typography.bodySmall,
                              color = MaterialTheme.colorScheme.error,
                          )
                      }
          """;

    /** A checkbox, which has no invalid intermediate state and so needs no error. */
    private static final String CHECKBOX_TEMPLATE
        = """
                  Row(modifier = Modifier.fillMaxWidth()) {
                      Checkbox(
                          checked = form.{field},
                          onCheckedChange = { state.edit{capitalized}(it) },
                          modifier = Modifier.pointerCursor(),
                      )
                      Text(text = uiText("{labelKey}", "{label}"){requiredMark})
                  }
          """;

    /**
     * The wording an attachment's action offers, chosen from its content type.
     *
     * <p>
     * Three families are distinguished because they are the three a person
     * treats differently: something to watch or listen to, something to look at,
     * and something to keep. Anything unrecognised is offered as a download,
     * which is the one action that always works.
     * </p>
     */
    private static final String AFFORDANCE_TEMPLATE
        = """

          @Composable
          private fun affordance(contentType: String): String = uiText(
              when {
                  contentType.startsWith("audio/") || contentType.startsWith("video/") -> UiText.PLAY
                  contentType.startsWith("image/") -> UiText.VIEW
                  else -> UiText.DOWNLOAD
              },
          )
          """;

    /** The attachment callbacks and picker the detail screen takes. */
    private static final String ATTACHMENT_PARAMETERS = """
                                                            picker: FilePicker? = null,
                                                            onOpenFile: (KmpStoredFile) -> Unit = {},
                                                        """;

    /** The attachment imports the detail screen needs. */
    private static final String ATTACHMENT_IMPORTS_TEMPLATE = """
                                                              import {clientRuntime}.KmpStoredFile
                                                              import {runtime}.FilePicker
                                                              import {runtime}.FileState
                                                              """;

    /**
     * The private composables every screen in the file shares.
     *
     * <p>
     * A field error's wording is deliberately not among them: it travels on the runtime's
     * {@code FieldError} itself, so a hand-written form words an error exactly as the generated one
     * does instead of repeating the mapping.
     * </p>
     */
    private static final String SHARED_COMPOSABLES_TEMPLATE
        = """

          /**
           * The bar each screen renders unless its host passes one of its own.
           *
           * Hoisted into a slot because a generated screen nested under an application's own
           * scaffold would otherwise show two bars, one above the other. Passing `null` for
           * `topBar` renders none, which is what a host that already has a bar wants; the
           * default keeps a screen used on its own looking exactly as before.
           */
          @OptIn(ExperimentalMaterial3Api::class)
          @Composable
          private fun ScreenTopBar(title: String, onBack: (() -> Unit)?) {
              TopAppBar(
                  title = { Text(text = title) },
                  navigationIcon = { BackAffordance(onBack) },
              )
          }

          /**
           * The one way back, shared by the list, the form and the detail so the three cannot drift.
           *
           * A null callback renders nothing rather than a dead control: a screen that is the
           * application's own root has nowhere to go back to, and an arrow that does nothing is
           * worse than no arrow.
           */
          @Composable
          private fun BackAffordance(onBack: (() -> Unit)?) {
              if (onBack != null) {
                  IconButton(onClick = onBack, modifier = Modifier.pointerCursor()) {
                      Icon(
                          imageVector = UiIcons.ArrowBack,
                          contentDescription = uiText(UiText.BACK),
                      )
                  }
              }
          }

          @Composable
          private fun LoadingState() {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  CircularProgressIndicator()
              }
          }

          /**
           * The one place a screen has nothing to show, whether because it failed or because there is
           * genuinely nothing. Both are centred rather than pinned to the top, so neither reads as a
           * list that has not finished loading.
           */
          @Composable
          private fun MessageState(text: String) {
              Box(
                  modifier = Modifier.fillMaxSize().padding(32.dp),
                  contentAlignment = Alignment.Center,
              ) {
                  Text(
                      text = text,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
              }
          }
          """;

    /** The entity placeholder. */
    private static final String ENTITY_KEY = "{entity}";

    /** The label placeholder. */
    private static final String LABEL_KEY = "{label}";

    /** The placeholder for the bundle key a label is translated under. */
    private static final String LABEL_MESSAGE_KEY = "{labelKey}";

    /** The placeholder for the bundle key a screen title is translated under. */
    private static final String TITLE_MESSAGE_KEY = "{titleKey}";

    /** The field placeholder. */
    private static final String FIELD_KEY = "{field}";

    /** The placeholder for an input's keyboard options. */
    private static final String KEYBOARD_KEY = "{keyboard}";

    /** The entity the screens are generated for. */
    private final EntityMetadata metadata;

    /** The entity's resolved frontend view surface. */
    private final FrontendViewModel view;

    /** Renders the role sets the write actions gate on. */
    private final ComposeRoleGate roleGate;

    /** Renders what the entity's row ownership changes on the screens. */
    private final ComposeOwnership ownership;

    /** Renders what the entity's write-restricted fields change on the form. */
    private final ComposeRestrictedWrites restricted;

    /** Renders the form as steps when the entity declared them. */
    private final ComposeWizardRenderer wizard;

    /** Draws a list row in the layout the entity chose. */
    private final ComposeListLayoutRenderer layout;

    /** The entity's attachments as its screens present them. */
    private final ComposeAttachments attachments;

    /** The ordered-children editors the entity's form offers. */
    private final ComposeChildrenEditors childrenEditors;

    /** What the entity's picture adds to the screens. */
    private final ComposeImageSection images;

    /**
     * Creates a generator for an entity's multiplatform screens.
     *
     * @param metadata   the entity the screens are generated for.
     * @param view       the entity's resolved frontend view surface.
     * @param storeFiles the entity's attachments: the first declaring image renditions is the record's
     *                   picture, leading each list row and shown on the detail screen with the control
     *                   replacing it; every other uploadable one gets its own section on the detail screen.
     */
    public ComposeScreenGenerator(
        final EntityMetadata metadata, final FrontendViewModel view, final StoreFileConfigs storeFiles) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.view = Objects.requireNonNull(view, "view");
        this.attachments = ComposeAttachments.of(metadata.entitySimpleName(), storeFiles);
        this.childrenEditors = ComposeChildrenEditors.of(metadata);
        this.images = new ComposeImageSection(attachments.images());
        this.roleGate = new ComposeRoleGate(this.metadata);
        this.ownership = new ComposeOwnership(this.metadata, this.view);
        this.restricted = new ComposeRestrictedWrites(this.metadata);
        this.wizard = new ComposeWizardRenderer(this.view);
        this.layout = new ComposeListLayoutRenderer(this.metadata.entitySimpleName(), this.view, this.images);
    }

    /**
     * Returns the package the generated screens are emitted into.
     *
     * @return the multiplatform frontend package.
     */
    public String packageName() {

        return ownerPackageName() + GENERATED_SUBPACKAGE;
    }

    /**
     * Returns the package the user-owned screens sit in.
     *
     * @return the multiplatform frontend package.
     */
    public String ownerPackageName() {

        return metadata.packageName() + ComposeStateGenerator.COMPOSE_SUBPACKAGE;
    }

    /**
     * Returns the generated file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return DEFAULT_PREFIX + metadata.entitySimpleName() + SCREEN_SUFFIX + ".kt";
    }

    /**
     * Renders the entity's list, detail and form screens.
     *
     * <p>
     * The edit and delete actions appear only when the entity's operation set
     * exposes update and delete — the state holder then has no intent for
     * them, and a button whose call does not exist would not compile.
     * </p>
     *
     * @return the generated Kotlin source.
     */
    public String generate() {

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        final String entity = metadata.entitySimpleName();
        final boolean editable = metadata.operations().hasUpdateById();
        return HEADER_TEMPLATE.replace("{stepImports}", wizard.imports())
            .replace("{layoutImports}", layout.imports())
            .replace("{keyboardImports}",
                ComposeKeyboards.importsFor(inputFields())
                    + ComposePickers.importsFor(inputFields())
                    + ownership.imports())
            .replace("{package}", packageName())
            .replace("{owner}", ownerPackageName())
            .replace(ComposeStateGenerator.RUNTIME_KEY, ComposeStateGenerator.RUNTIME_PACKAGE)
            .replace("{syncStateImport}",
                syncImports()
                    + attachmentImports()
                    + images.imports()
                    + childrenEditors.screenImports(ComposeStateGenerator.RUNTIME_PACKAGE, editable))
            .replace(ENTITY_KEY, entity)
            + LIST_TEMPLATE.replace("{row}", layout.row(this::columns))
                .replace(TITLE_KEY, view.menuTitle())
                .replace(TITLE_MESSAGE_KEY, TranslationTemplateWriter.entityKey(entity))
                .replace("{onAppear}", onAppear())
                .replace("{syncBanner}", GeneratedFragments.onlyIf(view.offline(), SYNC_BANNER))
                .replace("{filterOptions}", ComposeListFilters.screenOptions(view))
                .replace("{filterControl}", ComposeListFilters.screenControl(entity, view))
                .replace(WRITE_ROLES_KEY, roleGate.writeRoles())
                .replace(ENTITY_KEY, entity)
            + '\n'
            + DETAIL_TEMPLATE.replace("{detailRows}", detailRows())
                .replace("{imageSection}", images.detail())
                .replace(TITLE_KEY, view.menuTitle())
                .replace(TITLE_MESSAGE_KEY, TranslationTemplateWriter.entityKey(entity))
                .replace("{onEditParameter}", GeneratedFragments.onlyIf(editable, ON_EDIT_PARAMETER))
                .replace("{attachmentParameters}", GeneratedFragments.onlyIf(stores(), ATTACHMENT_PARAMETERS))
                .replace("{loadFilesEffect}", attachments.loadEffects())
                .replace("{attachments}", attachments.screenSections())
                .replace("{detailActions}", detailActions(editable))
                .replace("{ownedGate}", ownership.rowGate())
                .replace(WRITE_ROLES_KEY, roleGate.writeRoles())
                .replace(DELETE_ROLES_KEY, roleGate.deleteRoles())
                .replace(ENTITY_KEY, entity)
            + '\n'
            + FORM_TEMPLATE.replace("{inputs}", inputs())
                .replace("{sharingChoice}", ownership.sharingChoice())
                .replace("{formViewerParameter}", ComposeOwnership.formViewerParameter(metadata))
                .replace("{pickerOptions}", ComposePickers.optionsFor(inputFields()))
                .replace(TITLE_KEY, view.menuTitle())
                .replace(TITLE_MESSAGE_KEY, TranslationTemplateWriter.entityKey(entity))
                .replace("{save}", restricted.save(wizard.save(), editable))
                .replace("{formIdParameter}", GeneratedFragments.onlyIf(editable, FORM_ID_PARAMETER))
                .replace("{formEditEffect}",
                    GeneratedFragments.onlyIf(editable, FORM_EDIT_EFFECT + childrenEditors.loadEffects()))
                .replace("{childrenEditors}", GeneratedFragments.onlyIf(editable, childrenEditors.formSections()))
                .replace(ENTITY_KEY, entity)
            + SHARED_COMPOSABLES_TEMPLATE
            + GeneratedFragments.onlyIf(attachments.any(), AFFORDANCE_TEMPLATE);
    }

    private boolean stores() {

        return attachments.uploads();
    }

    private String attachmentImports() {

        return GeneratedFragments.onlyIf(stores(),
            '\n'
                + ATTACHMENT_IMPORTS_TEMPLATE
                    .replace(ComposeStateGenerator.CLIENT_RUNTIME_KEY, ComposeStateGenerator.CLIENT_RUNTIME_PACKAGE)
                    .replace(ComposeStateGenerator.RUNTIME_KEY, ComposeStateGenerator.RUNTIME_PACKAGE)
                    .stripTrailing());
    }

    // Only an offline screen has a sync to fail, so an online one must not import the store
    // runtime it does not otherwise depend on.
    private String syncImports() {

        return GeneratedFragments.onlyIf(view.offline(),
            SYNC_STATE_IMPORT.replace("{store}", ComposeStateGenerator.STORE_RUNTIME_PACKAGE));
    }

    private String detailActions(final boolean editable) {

        final StringBuilder actions = new StringBuilder(160);

        if (editable) {

            actions.append(EDIT_ACTION);
        }

        if (metadata.operations().hasDeleteById()) {

            actions.append(DELETE_ACTION);
        }
        return actions.toString();
    }

    // An offline list starts observing the store and asks for a sync; an online one fetches once.
    // The difference is only what the screen calls, which is why the presentation stays one
    // template rather than splitting into two.
    private String onAppear() {

        if (view.offline()) {

            return "state.observe(); state.sync()";
        }
        return "state.refresh()";
    }

    private String columns() {

        final List<String> accessors = new ArrayList<>();

        for (final FrontendFieldModel field: ComposeResponseFields.readable(view.columnFields())) {

            accessors.add(ComposeFieldKind.itemDisplay(field));
        }
        return String.join(", ", accessors);
    }

    private String detailRows() {

        final StringBuilder rows = new StringBuilder(240);

        for (final FrontendFieldModel field: ComposeResponseFields.readable(view.detailFields())) {

            rows.append(DETAIL_ROW_TEMPLATE.replace(LABEL_KEY, field.label())
                .replace(LABEL_MESSAGE_KEY,
                    TranslationTemplateWriter.fieldKey(metadata.entitySimpleName(), field.name()))
                .replace("{display}", ComposeFieldKind.itemDisplay(field)));
        }
        return rows.toString();
    }

    private String inputs() {

        if (wizard.isStepped()) {

            return wizard.inputs(this::inputsOf);
        }

        return inputsOf(inputFields());
    }

    private List<FrontendFieldModel> inputFields() {

        return view.editableFields().stream().filter(field -> !ownership.isOwnerField(field)).toList();
    }

    // The owner is never an input: the server decides it, so a typed owner could only be overruled
    // or refused. The sharing choice stands in for it where the viewer has a choice to make.
    private String inputsOf(final List<FrontendFieldModel> fields) {

        final String entity = metadata.entitySimpleName();
        final boolean editable = metadata.operations().hasUpdateById();
        final StringBuilder source = new StringBuilder(480);

        for (final FrontendFieldModel field: fields) {

            if (!ownership.isOwnerField(field)) {

                final String labelKey = ComposeConditionalFields.formLabelKey(entity, field);
                final String input
                    = inputTemplate(field).replace("{capitalized}", NamingConventions.capitalize(field.name()))
                        .replace(LABEL_KEY, ComposeConditionalFields.formLabel(field))
                        .replace(LABEL_MESSAGE_KEY, labelKey)
                        .replace("{requiredMark}", restricted.requiredMark(field, editable))
                        .replace(KEYBOARD_KEY, ComposeKeyboards.optionsFor(field))
                        .replace(FIELD_KEY, field.name());
                source.append(restricted.gate(field, ComposeConditionalFields.gate(field,
                    ComposeConditionalFields.nameChosenRow(field, input, labelKey))));
            }
        }
        return source.toString();
    }

    private static String inputTemplate(final FrontendFieldModel field) {

        return switch (ComposeFieldKind.of(field)) {

            case BOOLEAN -> CHECKBOX_TEMPLATE;
            case PICKER -> PICKER_TEMPLATE;
            default -> TEXT_INPUT_TEMPLATE;
        };
    }
}
