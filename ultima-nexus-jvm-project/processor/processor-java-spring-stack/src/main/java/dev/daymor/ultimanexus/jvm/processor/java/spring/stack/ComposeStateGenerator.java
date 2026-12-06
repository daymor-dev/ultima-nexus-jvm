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

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Emits an entity's multiplatform presentation state and state holder — the
 * frontend-logic half of the generated Compose screens.
 *
 * <p>
 * This half is deterministic from the view model: what the screen is showing,
 * whether a load is in flight, what the form currently holds, which values are
 * not yet acceptable, and which client call each intent maps to. It carries no
 * widget and no layout, so the screens generated beside it can be replaced
 * wholesale — by a different renderer or by hand-written Compose — while the
 * behaviour they drive stays identical. That split is the point: presentation
 * is the part a designer replaces, logic is the part that must keep matching
 * the backend.
 * </p>
 *
 * <p>
 * The state holder is a plain class over a {@code StateFlow} rather than a
 * platform {@code ViewModel}: the shared source set compiles for every target
 * and lifecycle ownership differs between them, so the holder takes the scope
 * it should run in and a consumer wraps it in whatever its platform expects.
 * Every state mutation goes through {@code MutableStateFlow.update}, because a
 * read-then-assign would silently discard a keystroke that landed while a
 * refresh was in flight — the canonical rotation-during-load scenario on a
 * device.
 * </p>
 *
 * {@snippet :
 * ComposeStateGenerator generator = new ComposeStateGenerator(metadata, view);
 *
 * output.write(generator.packageName(), generator.fileName(), generator.generate());
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeScreenGenerator
 * @since  0.9.0
 */
public final class ComposeStateGenerator {

    /** Suffix of the generated state-holder class. */
    public static final String STATE_HOLDER_SUFFIX = "ScreenState";

    /** Suffix of the generated immutable presentation-state class. */
    public static final String UI_STATE_SUFFIX = "UiState";

    /** Suffix of the generated editable-form-state class. */
    public static final String FORM_STATE_SUFFIX = "FormState";

    /** Subpackage the generated multiplatform frontend is emitted into. */
    public static final String COMPOSE_SUBPACKAGE = ".frontend.compose";

    /** The multiplatform frontend runtime package. */
    static final String RUNTIME_PACKAGE = "dev.daymor.ultimanexus.kmp.frontend";

    /** The multiplatform store runtime package. */
    static final String STORE_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.kmp.store";

    /** The multiplatform client runtime package. */
    static final String CLIENT_RUNTIME_PACKAGE = "dev.daymor.ultimanexus.kmp.client";

    /** The frontend-runtime package placeholder the import templates carry. */
    static final String RUNTIME_KEY = "{runtime}";

    /** The client-runtime package placeholder the import templates carry. */
    static final String CLIENT_RUNTIME_KEY = "{clientRuntime}";

    /** The file header: package declaration and the imports both holders use. */
    private static final String HEADER_TEMPLATE = """
                                                  package {package}

                                                  import kotlinx.coroutines.CoroutineScope
                                                  {jobImport}import kotlinx.coroutines.flow.MutableStateFlow
                                                  import kotlinx.coroutines.flow.StateFlow
                                                  import kotlinx.coroutines.flow.asStateFlow
                                                  import kotlinx.coroutines.flow.update
                                                  import kotlinx.coroutines.launch
                                                  """;

    /** The import only the online holder's read-cancellation needs. */
    private static final String JOB_IMPORT = "import kotlinx.coroutines.Job\n";

    /** The frontend-runtime imports both holders use. */
    private static final String FRONTEND_IMPORTS_TEMPLATE = """
                                                            import {runtime}.FieldError
                                                            import {runtime}.LoadState
                                                            {pickerImport}import {runtime}.toLoadState
                                                            """;

    /**
     * The imports only a relationship picker needs: the option type its source supplies, and the
     * runtime loader that turns that source into observable choices and a load state.
     *
     * <p>
     * Conditional because an unused import fails a {@code -Werror} Kotlin build, and most entities
     * declare no to-one relationship on their form.
     * </p>
     */
    private static final String PICKER_IMPORT = """
                                                import {runtime}.PickerOption
                                                import {runtime}.PickerOptions
                                                import {runtime}.PickerOptionsLoader
                                                """;

    /**
     * The import of the exception a holder catches when it calls the client.
     *
     * <p>
     * Kept apart from the shared header because the build rejects an unused
     * import, and an offline holder usually has no client call to catch — its
     * repository adapts a transport failure into sync state. It does name the
     * exception when the entity stores files, because attachments always travel
     * through the client.
     * </p>
     */
    private static final String CLIENT_EXCEPTION_IMPORT = "import {clientRuntime}.KmpClientException\n";

    /**
     * The import of the reference a picker submits.
     *
     * <p>
     * A relationship travels on the wire as a reference holding the target's id, so a form with a
     * picker names that type. Conditional because an unused import fails a {@code -Werror} Kotlin
     * build.
     * </p>
     */
    private static final String REFERENCE_IMPORT = "import {clientRuntime}.KmpReference\n";

    /** The imports only the offline holder uses. */
    private static final String OFFLINE_IMPORTS_TEMPLATE = """
                                                           import {store}.SyncState
                                                           import {store}.newLocalId
                                                           """;

    /** The observable presentation state and the state holder wrapping it. */
    private static final String HOLDER_TEMPLATE
        = """

          /** What the {entity} screen is currently showing. */
          public data class {entity}UiState(
              val items: List<{model}> = emptyList(),
              val selected: {model}? = null,
          {editingProperty}    val load: LoadState = LoadState.Idle,
              val saving: Boolean = false,
          {fileProperties}{imageProperties}{filterProperty}    val form: {entity}FormState = {entity}FormState(),
          )

          {formState}
          /**
           * Presentation state holder for `{entity}`.
           *
           * Do not edit; regenerated on every build.
           */
          public class {entity}ScreenState(
              private val client: {client},
              private val scope: CoroutineScope,
          {pickerParameters}) {

              private val mutableState = MutableStateFlow({entity}UiState())

              public val state: StateFlow<{entity}UiState> = mutableState.asStateFlow(){pickerFlows}{imageProperty}

              // Reads share one job so a newer read cancels the one it supersedes — otherwise two
              // racing refreshes could land out of order and leave stale rows on screen as the
              // latest. Writes are deliberately not cancelled: a submit abandoned mid-flight could
              // leave the server holding a change the screen no longer reports.
              private var reading: Job? = null

              public fun refresh() {
                  read {
                      val items = {onlineRead}
                      mutableState.update { it.copy(items = items, load = LoadState.Idle) }
                  }
              }

              public fun select(id: String) {
                  read {
                      val selected = client.findById(id)
                      mutableState.update { it.copy(selected = selected, load = LoadState.Idle) }
                  }
              }

              public fun clearSelection() {
                  mutableState.update { it.copy(selected = null) }
              }
          {editFunction}{editIntents}{filterIntents}
              public fun submit(onSuccess: ({model}?) -> Unit = {}) {
                  // Validity is read from the form as it will be AFTER submitting, because a
                  // required-field error is deliberately withheld until then: checking the
                  // pre-submit form would find an untouched form valid and send it.
                  mutableState.update { it.copy(form = it.form.copy(submitted = true)) }
                  val current = mutableState.value
                  val form = current.form

                  // A save already in flight refuses a second one: a double tap would otherwise
                  // send the same create twice, and the server would honour both.
                  if (!form.isValid || current.saving) {
                      return
                  }
                  mutableState.update { it.copy(saving = true) }
                  // onSuccess runs only after the write landed, so a screen can navigate away on
                  // it without abandoning a form that was invalid or a save that failed. It is
                  // handed the row the server returned, so a caller can go on to use the record
                  // it just made; null when the server answered without a body.
                  scope.launch {
                      try {
          {submitWrite}
                          mutableState.update {
                              it.copy(form = {entity}FormState(){clearEditing}, load = LoadState.Idle, saving = false)
                          }
                          refresh()
                          onSuccess(saved)
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy(load = failure.toLoadState(), saving = false) }
                      }
                  }
              }
          {deleteFunction}{fileIntents}{imageIntents}{companion}
              // Every read shares one shape: mark the load in flight, run the call off the caller's
              // thread, apply the result through update so edits made meanwhile survive, and turn a
              // transport failure into state rather than letting it escape into a composition that
              // has no way to catch it.
              private fun read(call: suspend () -> Unit) {
                  reading?.cancel()
                  reading = scope.launch {
                      mutableState.update { it.copy(load = LoadState.Loading) }
                      try {
                          call()
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy(load = failure.toLoadState()) }
                      }
                  }
              }
          }
          """;

    /**
     * The offline peer of {@link #HOLDER_TEMPLATE}, reading through the local
     * store instead of calling the client.
     *
     * <p>
     * Three things differ, and each follows from the store being the source of
     * truth. The rows are <em>collected</em> rather than fetched, so a
     * background sync that pulled newer rows reaches a screen that is already
     * composed. Reads never report {@code Loading}, because the store answers
     * from what it already holds and a spinner there would be a lie. And
     * {@code sync} is reported separately from {@code load}, because with a
     * local store those genuinely differ: the screen has its data while its
     * changes may still be owed to the server.
     * </p>
     */
    private static final String OFFLINE_HOLDER_TEMPLATE
        = """

          /** What the {entity} screen is currently showing. */
          public data class {entity}UiState(
              val items: List<{model}> = emptyList(),
              val selected: {model}? = null,
          {editingProperty}    val load: LoadState = LoadState.Idle,
              val saving: Boolean = false,
              val sync: SyncState = SyncState.Synced,
              val pending: Int = 0,
          {fileProperties}{imageProperties}{filterProperty}    val form: {entity}FormState = {entity}FormState(),
          )

          {formState}
          /**
           * Offline-first presentation state holder for `{entity}`.
           *
           * Do not edit; regenerated on every build.
           */
          public class {entity}ScreenState(
              private val repository: {entity}{repositorySuffix},
          {offlineFileClient}    private val scope: CoroutineScope,
          {pickerParameters}) {

              private val mutableState = MutableStateFlow({entity}UiState())

              public val state: StateFlow<{entity}UiState> = mutableState.asStateFlow(){pickerFlows}{imageProperty}

              {offlineRowsProperty}private var observing: Job? = null

              // Started once, not per read: the store is the source of truth, so a sync that pulled
              // newer rows has to reach a screen that is already composed. Guarded because the
              // screen calls this on every entry — navigating away and back, or an Android
              // configuration change, would otherwise start a second pair of collectors on a scope
              // that outlives the composition, and every later emission would be applied twice.
              public fun observe() {
                  if (observing != null) {
                      return
                  }
                  observing = scope.launch {
                      launch {
                          repository.observeAll().collect { rows ->
                              {offlineRows}
                          }
                      }
                      launch {
                          repository.observePendingCount().collect { count ->
                              mutableState.update { it.copy(pending = count) }
                          }
                      }
                  }
              }

              // Stops the collectors started by observe(). The scope belongs to the caller, so a
              // holder that outlives one screen can be detached without cancelling that scope.
              public fun stopObserving() {
                  observing?.cancel()
                  observing = null
              }

              public fun select(id: String) {
                  scope.launch {
                      val selected = repository.findById(id)
                      mutableState.update { it.copy(selected = selected) }
                  }
              }

              public fun clearSelection() {
                  mutableState.update { it.copy(selected = null) }
              }

              // Reaching the server is the only part that can fail, so it is the only part that
              // reports a sync outcome. It never throws: the engine turns a failure into state.
              public fun sync() {
                  mutableState.update { it.copy(sync = SyncState.Syncing) }
                  scope.launch {
                      val outcome = repository.sync()
                      mutableState.update { it.copy(sync = outcome) }
                  }
              }
          {editFunction}{editIntents}{filterIntents}
              public fun submit(onSuccess: () -> Unit = {}) {
                  // Validity is read from the form as it will be AFTER submitting, because a
                  // required-field error is deliberately withheld until then: checking the
                  // pre-submit form would find an untouched form valid and send it.
                  mutableState.update { it.copy(form = it.form.copy(submitted = true)) }
                  val current = mutableState.value
                  val form = current.form

                  if (!form.isValid || current.saving) {
                      return
                  }
                  mutableState.update { it.copy(saving = true) }
                  // The form is cleared as soon as the write is queued, because queuing is what
                  // makes it durable — waiting for the server would refuse the edit while offline,
                  // which is the whole thing a local store exists to avoid. onSuccess runs once it
                  // is queued, so a screen can navigate away without abandoning an invalid form.
                  // It is handed nothing: the row exists only once the server has accepted it.
                  scope.launch {
          {submitWrite}
                      mutableState.update { it.copy(form = {entity}FormState(){clearEditing}, saving = false) }
                      sync()
                      onSuccess()
                  }
              }
          {deleteFunction}{fileIntents}{imageIntents}{companion}}
          """;

    /** The online edit intent: loads the record and seeds the form from it. */
    private static final String EDIT_FUNCTION_TEMPLATE
        = """

              // Renders the loaded row back into the form, so submitting replaces the record
              // rather than creating a copy of it.
              public fun edit(id: String) {
                  read {
                      val item = client.findById(id)
                      if (item == null) {
                          mutableState.update { it.copy(load = LoadState.Idle) }
                          return@read
                      }
                      val form = {entity}FormState(
          {seededForm}            )
                      mutableState.update { it.copy(editing = id, form = form, load = LoadState.Idle) }
                  }
              }
          """;

    /** The offline edit intent: reads the row from the store and seeds the form from it. */
    private static final String OFFLINE_EDIT_FUNCTION_TEMPLATE
        = """

              // Renders the stored row back into the form, so submitting replaces the record
              // rather than queuing a copy under a fresh identity.
              public fun edit(id: String) {
                  scope.launch {
                      val item = repository.findById(id) ?: return@launch
                      val form = {entity}FormState(
          {seededForm}            )
                      mutableState.update { it.copy(editing = id, form = form) }
                  }
              }
          """;

    /** The online delete intent. */
    private static final String DELETE_FUNCTION_TEMPLATE
        = """

              public fun delete(id: String) {
                  scope.launch {
                      try {
                          client.deleteById(id)
                          mutableState.update { it.copy(selected = null) }
                          refresh()
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy(load = failure.toLoadState()) }
                      }
                  }
              }
          """;

    /** The offline delete intent. */
    private static final String OFFLINE_DELETE_TEMPLATE = """

                                                              public fun delete(id: String) {
                                                                  scope.launch {
                                                                      repository.delete(id)
                                                                      sync()
                                                                  }
                                                              }
                                                          """;

    /** The identity of the record being edited, absent while creating. */
    private static final String EDITING_PROPERTY = "    val editing: String? = null,\n";

    /** The indentation of the online submit's write, inside its launch and try. */
    private static final String ONLINE_WRITE_INDENT = "                ";

    /** The indentation of the offline submit's write, inside its launch. */
    private static final String OFFLINE_WRITE_INDENT = "            ";

    /** The indentation one nesting level adds. */
    private static final String LEVEL_INDENT = "    ";

    /** The indentation of one seeded form argument — the same nesting depth as the online write. */
    private static final String SEEDED_FORM_INDENT = ONLINE_WRITE_INDENT;

    /** One intent per editable field, each replacing the field it owns. */
    private static final String EDIT_INTENT_TEMPLATE
        = """

              public fun edit{capitalized}(value: {type}) {
                  mutableState.update { it.copy(form = it.form.copy({field} = value{cleared})) }
              }
          """;

    /** The opening of the holder's companion, emitted only when it declares something. */
    private static final String COMPANION_OPEN = "\n    public companion object {\n";

    /** The closing of the holder's companion. */
    private static final String COMPANION_CLOSE = "    }\n";

    /** The attachment imports, emitted only when the entity stores files. */
    private static final String FILE_IMPORTS_TEMPLATE = """
                                                        import {clientRuntime}.KmpStoredFile
                                                        import {runtime}.FilePicker
                                                        import {runtime}.FileState
                                                        """;

    /** The client an offline holder additionally takes, to reach attachments. */
    private static final String OFFLINE_FILE_CLIENT = "    private val client: {client},\n";

    /** The entity the state is generated for. */
    private final EntityMetadata metadata;

    /** The entity's resolved frontend view surface. */
    private final FrontendViewModel view;

    /** The entity's attachments as its screens present them. */
    private final ComposeAttachments attachments;

    /** The ordered-children editors the entity's form offers. */
    private final ComposeChildrenEditors childrenEditors;

    /** What the entity's picture adds to the holder. */
    private final ComposeImageState images;

    /**
     * Creates a generator for an entity's multiplatform presentation state.
     *
     * @param metadata   the entity the state is generated for.
     * @param view       the entity's resolved frontend view surface.
     * @param storeFiles the entity's attachments: the first declaring image renditions is the record's
     *                   picture, which the holder loads and sends; every other uploadable one gets its own
     *                   listing and intents.
     */
    public ComposeStateGenerator(
        final EntityMetadata metadata, final FrontendViewModel view, final StoreFileConfigs storeFiles) {

        this.metadata = Objects.requireNonNull(metadata, "metadata");
        this.view = Objects.requireNonNull(view, "view");
        this.attachments = ComposeAttachments.of(metadata.entitySimpleName(), storeFiles);
        this.childrenEditors = ComposeChildrenEditors.of(metadata);
        this.images = new ComposeImageState(attachments.images());
    }

    /**
     * Returns the package the generated state is emitted into.
     *
     * @return the multiplatform frontend package.
     */
    public String packageName() {

        return metadata.packageName() + COMPOSE_SUBPACKAGE;
    }

    /**
     * Returns the generated file name.
     *
     * @return the Kotlin file name.
     */
    public String fileName() {

        return metadata.entitySimpleName() + STATE_HOLDER_SUFFIX + ".kt";
    }

    /**
     * Renders the presentation state, the validated form state, and the state
     * holder.
     *
     * <p>
     * The edit and delete intents are emitted only when the entity's operation
     * set exposes update and delete: the generated client and repository then
     * have no call for them, so emitting the intents anyway would not compile.
     * </p>
     *
     * @return the generated Kotlin source.
     */
    public String generate() {

        final boolean editable = metadata.operations().hasUpdateById();

        // Placeholders are substituted rather than formatted: a format string would have to spell
        // its line breaks as %n, which resolves to the platform separator and would make the
        // generated source differ between the machines that build it.
        return header()
            + body()
                .replace("{formState}",
                    ComposeListFilters.filterClass(metadata.entitySimpleName(), view,
                        KotlinTypeNames.render(DomainTypes.responseOf(metadata)))
                        + new ComposeFormStateGenerator(metadata, view).generate())
                .replace("{filterProperty}", ComposeListFilters.uiStateProperty(metadata.entitySimpleName(), view))
                .replace("{onlineRead}", ComposeListFilters.onlineRead(view))
                .replace("{filterIntents}", ComposeListFilters.intents(metadata.entitySimpleName(), view))
                .replace("{offlineRows}", ComposeListFilters.offlineRows(view))
                .replace("{offlineRowsProperty}",
                    ComposeListFilters.offlineRowsProperty(view,
                        KotlinTypeNames.render(DomainTypes.responseOf(metadata))))
                .replace("{editingProperty}", GeneratedFragments.onlyIf(editable, EDITING_PROPERTY))
                .replace("{editFunction}", editFunction(editable))
                .replace("{deleteFunction}",
                    GeneratedFragments.onlyIf(metadata.operations().hasDeleteById(), deleteFunction()))
                .replace("{submitWrite}", submitWrite(editable))
                .replace("{clearEditing}", GeneratedFragments.onlyIf(editable, ", editing = null"))
                .replace("{editIntents}", editIntents())
                .replace("{fileProperties}", attachments.stateProperties() + childrenEditors.stateProperties())
                .replace("{fileIntents}", attachments.intents() + childrenEditors.intents())
                .replace("{imageProperties}", images.uiStateProperty())
                .replace("{imageProperty}", images.holderProperty())
                .replace("{imageIntents}", images.intents())
                .replace("{companion}", companion())
                .replace("{offlineFileClient}", offlineFileClient())
                .replace("{seededForm}", seededForm())
                .replace("{repositorySuffix}", ComposeStoreGenerator.REPOSITORY_SUFFIX)
                .replace("{model}", KotlinTypeNames.render(DomainTypes.responseOf(metadata)))
                .replace("{client}", clientType())
                .replace("{pickerParameters}", ComposePickers.parametersFor(ComposeListFilters.optionFields(view)))
                .replace("{pickerFlows}", ComposePickers.flowsFor(ComposeListFilters.optionFields(view)))
                .replace("{entity}", metadata.entitySimpleName());
    }

    private String body() {

        if (view.offline()) {

            return OFFLINE_HOLDER_TEMPLATE;
        }
        return HOLDER_TEMPLATE;
    }

    private String editFunction(final boolean editable) {

        if (!editable) {

            return "";
        }

        if (view.offline()) {

            return OFFLINE_EDIT_FUNCTION_TEMPLATE;
        }
        return EDIT_FUNCTION_TEMPLATE;
    }

    private String deleteFunction() {

        if (view.offline()) {

            return OFFLINE_DELETE_TEMPLATE;
        }
        return DELETE_FUNCTION_TEMPLATE;
    }

    // Built with explicit indentation rather than as a text block, because a text block strips
    // the common leading whitespace these nested lines must keep to land inside the launch.
    private String submitWrite(final boolean editable) {

        final String indent = GeneratedFragments.either(view.offline(), OFFLINE_WRITE_INDENT, ONLINE_WRITE_INDENT);
        final StringBuilder write = new StringBuilder(requestBinding(indent));
        final String save = GeneratedFragments.either(view.offline(), "repository.save(request, newLocalId())",
            "client.save(request)");
        // Only the online write yields a row: an offline one is queued, and the server has not made
        // the row yet.
        final String binding = GeneratedFragments.either(view.offline(), "", "val saved = ");

        if (!editable) {

            return write.append(indent).append(binding).append(save).toString();
        }
        final String update = GeneratedFragments.either(view.offline(), "repository.update(request, editing)",
            "client.updateById(editing, request)");
        return write.append(indent)
            .append("val editing = current.editing\n")
            .append(indent)
            .append(binding)
            .append("if (editing == null) {\n")
            .append(indent)
            .append(LEVEL_INDENT)
            .append(save)
            .append('\n')
            .append(indent)
            .append("} else {\n")
            .append(indent)
            .append(LEVEL_INDENT)
            .append(update)
            .append('\n')
            .append(indent)
            .append('}')
            .toString();
    }

    // One argument per line, because a wide entity would otherwise render one unreadable line.
    private String requestBinding(final String indent) {

        final StringBuilder binding = new StringBuilder(indent).append("val request = ")
            .append(KotlinTypeNames.render(DomainTypes.requestOf(metadata)))
            .append("(\n");

        for (final FrontendFieldModel field: view.editableFields()) {

            binding.append(indent)
                .append(LEVEL_INDENT)
                .append(field.name())
                .append(" = form.")
                .append(field.name())
                .append("Value,\n");
        }
        return binding.append(indent).append(")\n").toString();
    }

    // The framework imports are emitted in package order — client, then frontend, then store —
    // matching the order the other generated files already use, so every generated file in the
    // package reads the same way.
    private String header() {

        final String frontendImports = FRONTEND_IMPORTS_TEMPLATE
            .replace("{pickerImport}",
                GeneratedFragments.onlyIf(!ComposeListFilters.optionFields(view).isEmpty(), PICKER_IMPORT))
            .replace(RUNTIME_KEY, RUNTIME_PACKAGE);
        final String frameworkImports;

        if (view.offline()) {

            // An offline holder normally never catches a transport failure — its repository adapts
            // one into sync state — but attachments always go through the client, so a file-storing
            // offline entity does name the exception after all.
            frameworkImports = GeneratedFragments.onlyIf(reachesClient(),
                CLIENT_EXCEPTION_IMPORT.replace(CLIENT_RUNTIME_KEY, CLIENT_RUNTIME_PACKAGE))
                + frontendImports
                + OFFLINE_IMPORTS_TEMPLATE.replace("{store}", STORE_RUNTIME_PACKAGE);
        } else {

            frameworkImports
                = CLIENT_EXCEPTION_IMPORT.replace(CLIENT_RUNTIME_KEY, CLIENT_RUNTIME_PACKAGE) + frontendImports;
        }
        final String referenceImport = GeneratedFragments.onlyIf(ComposePickers.anyPicker(view.editableFields()),
            REFERENCE_IMPORT.replace(CLIENT_RUNTIME_KEY, CLIENT_RUNTIME_PACKAGE));
        final String fileImports = GeneratedFragments.onlyIf(attachments.any(),
            FILE_IMPORTS_TEMPLATE.replace(CLIENT_RUNTIME_KEY, CLIENT_RUNTIME_PACKAGE)
                .replace(RUNTIME_KEY, RUNTIME_PACKAGE));
        return HEADER_TEMPLATE.replace("{package}", packageName()).replace("{jobImport}", JOB_IMPORT)
            + frameworkImports
            + referenceImport
            + fileImports
            + childrenEditors.stateImports(RUNTIME_PACKAGE)
            + images.imports(attachments.any());
    }

    // Attachments and the picture always go through the client, even on an offline screen: the local
    // store holds rows, not bytes.
    boolean reachesClient() {

        return attachments.any() || images.applies() || childrenEditors.any();
    }

    private String clientType() {

        return metadata.packageName()
            + KmpClientGenerator.CLIENT_SUBPACKAGE
            + '.'
            + metadata.entitySimpleName()
            + KmpClientGenerator.CLIENT_SUFFIX;
    }

    // The inverse of the form's parsed accessors: each stored value rendered back to the text or
    // switch state the input is bound to, so editing starts from what the record holds. One
    // argument per line, because a wide entity would otherwise render one unreadable line.
    private String seededForm() {

        final StringBuilder arguments = new StringBuilder(160);

        for (final FrontendFieldModel field: view.editableFields()) {

            arguments.append(SEEDED_FORM_INDENT)
                .append(field.name())
                .append(" = ")
                .append(ComposeFieldKind.of(field).formExpression("item." + field.name()))
                .append(",\n");
        }
        return arguments.toString();
    }

    // Emitted only for an offline entity that stores files: the online holder already takes the
    // client as its only collaborator, so adding it again would declare the parameter twice.
    private String offlineFileClient() {

        if (!view.offline() || !reachesClient()) {

            return "";
        }
        return OFFLINE_FILE_CLIENT;
    }

    // Declared only when something belongs in it: an empty companion is noise in every entity that
    // stores no file.
    private String companion() {

        final String members = attachments.acceptedTypesConstants() + images.companionMembers();

        if (members.isEmpty()) {

            return "";
        }
        return COMPANION_OPEN + members + COMPANION_CLOSE;
    }

    private String editIntents() {

        final StringBuilder source = new StringBuilder(240);

        for (final FrontendFieldModel field: view.editableFields()) {

            source.append(EDIT_INTENT_TEMPLATE.replace("{capitalized}", NamingConventions.capitalize(field.name()))
                .replace("{type}", ComposeFieldKind.of(field).formType())
                .replace("{cleared}", ComposeConditionalFields.clearedWith(field, view.editableFields()))
                .replace("{field}", field.name()));
        }
        return source.toString();
    }
}
