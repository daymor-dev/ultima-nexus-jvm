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
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;

/**
 * What a parent's ordered-children editors add to its generated Compose screens: a working list in the presentation
 * state, the intents of the state holder that read, shape and store it, and the editor on the parent's form.
 *
 * <p>
 * The list and every change to it live in the runtime ({@code ChildrenEditorModel}), so the generated holder only
 * delegates: it reads the editor and stores the list through the generated client, which reaches the endpoints that ask
 * the parent's own read and write rules. Nothing is stored until the person presses save, and then the whole list goes
 * at once. An editor is offered on the form of a stored parent only, because the children of a parent that does not
 * exist yet have nothing to be children of, and only where the entity can be updated, since that is when its form is
 * given the record being edited.
 * </p>
 *
 * {@snippet :
 *
 * ComposeChildrenEditors editors = ComposeChildrenEditors.of(metadata);
 *
 * String intents = editors.intents();
 * }
 *
 * @param  entity  the parent's simple name.
 * @param  editors the collections declaring the editor, in declaration order.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
record ComposeChildrenEditors(String entity, List<KmpChildrenEditors> editors) {

    /** The runtime package placeholder. */
    private static final String RUNTIME_KEY = "{runtime}";

    /** The presentation-state property of one editor. */
    private static final String PROPERTY_TEMPLATE
        = "    val {property}: ChildrenEditorModel = ChildrenEditorModel(),\n";

    /**
     * The state holder's intents of one editor.
     *
     * <p>
     * Reading and storing report a failure as state, never as an exception: a screen has no way to catch one. A failed
     * store keeps the rows as they were typed so the person can press save again, and the answer to a store replaces
     * them with what the server kept, which is what proves the order held.
     * </p>
     */
    private static final String INTENTS_TEMPLATE
        = """

              public fun load{Collection}Editor(id: String) {
                  mutableState.update { it.copy({property} = it.{property}.loading()) }
                  scope.launch {
                      try {
                          val editor = client.{read}(id)
                          mutableState.update {
                              val shown = editor?.let { loaded -> it.{property}.replacedBy(loaded) }
                              it.copy({property} = shown ?: ChildrenEditorModel())
                          }
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy({property} = it.{property}.failed(failure.toLoadState())) }
                      }
                  }
              }

              public fun add{Collection}Row() {
                  mutableState.update { it.copy({property} = it.{property}.added()) }
              }

              public fun move{Collection}Row(index: Int, step: Int) {
                  mutableState.update { it.copy({property} = it.{property}.moved(index, step)) }
              }

              public fun remove{Collection}Row(index: Int) {
                  mutableState.update { it.copy({property} = it.{property}.removed(index)) }
              }

              public fun edit{Collection}Cell(index: Int, name: String, text: String) {
                  mutableState.update { it.copy({property} = it.{property}.edited(index, name, text)) }
              }

              public fun save{Collection}Editor(id: String) {
                  val editor = mutableState.value.{property}
                  if (!editor.canSave()) {
                      return
                  }
                  mutableState.update { it.copy({property} = it.{property}.storing()) }
                  scope.launch {
                      try {
                          val stored = client.{replace}(id, editor.rows)
                          mutableState.update {
                              val kept = stored?.let { answer -> it.{property}.replacedBy(answer, stored = true) }
                              it.copy({property} = kept ?: it.{property}.copy(saving = false))
                          }
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy({property} = it.{property}.failed(failure.toLoadState())) }
                      }
                  }
              }
          """;

    /** The editor on the form of a stored parent. */
    private static final String SECTION_TEMPLATE = """


                                                           if (id != null) {
                                                               ChildrenEditorSection(
                                                                   heading = uiText("{headingKey}", "{heading}"),
                                                                   model = current.{property},
                                                                   onAdd = state::add{Collection}Row,
                                                                   onMove = state::move{Collection}Row,
                                                                   onRemove = state::remove{Collection}Row,
                                                                   onEdit = state::edit{Collection}Cell,
                                                                   onSave = { state.save{Collection}Editor(id) },
                                                                   onRetry = { state.load{Collection}Editor(id) },
                                                               )
                                                           }
                                                   """.stripTrailing();

    /** Reads the editor when the form opens on a stored parent. */
    private static final String LOAD_EFFECT_TEMPLATE
        = "    LaunchedEffect(id) { id?.let { state.load{Collection}Editor(it) } }\n";

    /** The runtime imports the state holder needs, in the frontend runtime's import group. */
    private static final String STATE_IMPORTS = "import {runtime}.ChildrenEditorModel\n";

    /** The runtime import the screens need. */
    private static final String SCREEN_IMPORTS = "\nimport {runtime}.ChildrenEditorSection";

    /**
     * The editors of an entity as its screens present them.
     *
     * @param  metadata the parent entity.
     * @return          the editors; none when the entity declares no editor.
     */
    static ComposeChildrenEditors of(final EntityMetadata metadata) {

        return new ComposeChildrenEditors(metadata.entitySimpleName(), KmpChildrenEditors.of(metadata));
    }

    /**
     * The presentation-state property holding an editor's working list.
     *
     * @param  collection the parent's collection field.
     * @return            the collection and {@code Editor}.
     */
    static String property(final String collection) {

        return collection + "Editor";
    }

    /**
     * Whether the entity has any editor.
     *
     * @return {@code true} when at least one collection declares it.
     */
    boolean any() {

        return !editors.isEmpty();
    }

    /**
     * The presentation-state properties, one per editor.
     *
     * @return the properties, or empty.
     */
    String stateProperties() {

        return joined(editor -> named(PROPERTY_TEMPLATE, editor));
    }

    /**
     * The state holder's intents, for every editor.
     *
     * @return the intents, or empty.
     */
    String intents() {

        return joined(editor -> named(INTENTS_TEMPLATE, editor));
    }

    /**
     * The import the state holder needs.
     *
     * @param  runtime the frontend runtime package.
     * @return         the import, or empty.
     */
    String stateImports(final String runtime) {

        return GeneratedFragments.onlyIf(any(), STATE_IMPORTS.replace(RUNTIME_KEY, runtime));
    }

    /**
     * The import the screens need.
     *
     * @param  runtime  the frontend runtime package.
     * @param  editable whether the entity can be updated, which is when its form is given the record being edited and
     *                  so offers the editor.
     * @return          the import, or empty.
     */
    String screenImports(final String runtime, final boolean editable) {

        return GeneratedFragments.onlyIf(any() && editable, SCREEN_IMPORTS.replace(RUNTIME_KEY, runtime));
    }

    /**
     * The editors on the form, below its save.
     *
     * @return the sections, or empty.
     */
    String formSections() {

        return joined(editor -> named(SECTION_TEMPLATE, editor));
    }

    /**
     * The effects reading each editor when the form opens.
     *
     * @return the effects, or empty.
     */
    String loadEffects() {

        return joined(editor -> named(LOAD_EFFECT_TEMPLATE, editor));
    }

    private String joined(final Function<KmpChildrenEditors, String> rendered) {

        final StringBuilder joined = new StringBuilder();

        for (final KmpChildrenEditors editor: editors) {

            joined.append(rendered.apply(editor));
        }
        return joined.toString();
    }

    private String named(final String template, final KmpChildrenEditors editor) {

        final String collection = editor.collection();

        return template.replace("{property}", property(collection))
            .replace("{Collection}", NamingConventions.capitalize(collection))
            .replace("{read}", editor.readMethod())
            .replace("{replace}", editor.replaceMethod())
            .replace("{headingKey}", TranslationTemplateWriter.fieldKey(entity, collection))
            .replace("{heading}", FrontendViewModel.labelOf(collection));
    }
}
