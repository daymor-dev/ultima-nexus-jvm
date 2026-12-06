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

import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.i18n.TranslationTemplateWriter;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;

/**
 * One uploadable attachment as the generated Compose screens manage it: its listing and state in the
 * presentation state, its load, attach and remove intents in the state holder, the media types its picker
 * offers, and its section on the detail screen.
 *
 * <p>
 * Every uploadable attachment of an entity gets one, so a record carrying a document and a recording shows
 * both. Its members are named after it — {@code recordingFiles}, {@code loadRecordingFiles},
 * {@code attachRecordingFile} — and the unnamed attachment keeps the plain {@code files},
 * {@code loadFiles} and {@code attachFile}.
 * </p>
 *
 * {@snippet :
 *
 * ComposeAttachmentSection section = new ComposeAttachmentSection("Ticket", attachment);
 *
 * String intents = section.intents();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ComposeAttachmentSection {

    /** The attachment properties, emitted only when the entity stores files. */
    private static final String STATE_PROPERTIES_TEMPLATE = """
                                                                val {files}: List<KmpStoredFile> = emptyList(),
                                                                val {fileState}: FileState = FileState.Idle,
                                                            """;

    /**
     * The attachment intents, emitted only when the entity stores files.
     *
     * <p>
     * Attachments go through the client even on an offline screen: the local
     * store holds rows, not bytes, so there is nothing to queue a file into and
     * an upload that appeared to succeed offline would be a lie. That is why the
     * offline holder takes a client alongside its repository.
     * </p>
     *
     * <p>
     * The accepted content types travel as a constant rather than being read
     * from the server, because the picker needs them before any call is made —
     * and it is a chooser filter either way, never the enforcement.
     * </p>
     */
    private static final String INTENTS_TEMPLATE
        = """

              public fun {loadFiles}(id: String) {
                  scope.launch {
                      try {
                          val listed = client.{listFiles}(id)
                          mutableState.update { it.copy({files} = listed, {fileState} = FileState.Idle) }
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy({fileState} = FileState.Failed(failure.failure)) }
                      }
                  }
              }

              // The picker runs before the busy state is set: a dismissed chooser must leave the
              // screen exactly as it was, not flash a spinner for an upload that never started.
              public fun {attachFile}(id: String, picker: FilePicker) {
                  scope.launch {
                      val chosen = picker.pick({acceptedTypes}) ?: return@launch
                      mutableState.update { it.copy({fileState} = FileState.Busy) }
                      try {
                          client.{uploadFile}(id, chosen)
                          {loadFiles}(id)
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy({fileState} = FileState.Failed(failure.failure)) }
                      }
                  }
              }

              public fun {removeFile}(id: String, fileId: String) {
                  mutableState.update { it.copy({fileState} = FileState.Busy) }
                  scope.launch {
                      try {
                          client.{deleteFile}(id, fileId)
                          {loadFiles}(id)
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy({fileState} = FileState.Failed(failure.failure)) }
                      }
                  }
              }
          """;

    /** The accepted-content-type constant backing the picker's filter. */
    private static final String ACCEPTED_TYPES_TEMPLATE
        = """

                  /** The media types the picker offers; empty offers any. */
                  public val {acceptedTypes}: List<String> =
                      listOf({contentTypes})
          """;

    /**
     * The detail screen's attachment section, emitted only when the entity stores files.
     *
     * <p>
     * The affordance a row offers is chosen from the stored content type rather
     * than from the filename's extension: the extension is whatever the
     * uploader's filesystem happened to call the file, while the content type is
     * what the server recorded and what a player or an image decoder actually
     * needs. Opening an attachment is a callback, not a call — a framework
     * cannot know whether "open" means an in-app player, a preview pane, or the
     * platform's own viewer, and it must not decide.
     * </p>
     *
     * <p>
     * A platform supplying no {@code FilePicker} gets a sentence saying so, rather
     * than the attach control simply not being drawn. Hiding it left the section
     * heading and any "file required" state in place with nothing able to satisfy
     * them — a screen asking for something it will not let anyone provide — and a
     * hidden control tells a screen reader nothing at all.
     * </p>
     */
    private static final String SCREEN_SECTION_TEMPLATE
        = """

                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                          Row(
                              modifier = Modifier.fillMaxWidth(),
                              verticalAlignment = Alignment.CenterVertically,
                          ) {
                              Text(
                                  modifier = Modifier.weight(1f),
                                  text = {heading},
                                  style = MaterialTheme.typography.titleSmall,
                              )
                              if (picker != null) {
                                  TextButton(
                                      enabled = current.{fileState} != FileState.Busy,
                                      onClick = { state.{attachFile}(id, picker) },
                                      modifier = Modifier.pointerCursor(current.{fileState} != FileState.Busy),
                                  ) {
                                      Text(text = uiText(UiText.ADD))
                                  }
                              } else {
                                  Text(
                                      text = uiText(UiText.ATTACHMENTS_UNSUPPORTED),
                                      style = MaterialTheme.typography.bodySmall,
                                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                                  )
                              }
                          }

                          (current.{fileState} as? FileState.Failed)?.let { failed ->
                              Text(
                                  text = failed.message(),
                                  style = MaterialTheme.typography.bodySmall,
                                  color = MaterialTheme.colorScheme.error,
                              )
                          }

                          if (current.{fileState} == FileState.Busy) {
                              CircularProgressIndicator()
                          }

                          for (file in current.{files}) {
                              Row(
                                  modifier = Modifier.fillMaxWidth(),
                                  verticalAlignment = Alignment.CenterVertically,
                              ) {
                                  Column(modifier = Modifier.weight(1f)) {
                                      Text(text = file.filename, style = MaterialTheme.typography.bodyMedium)
                                      Text(
                                          text = file.contentType,
                                          style = MaterialTheme.typography.labelSmall,
                                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                                      )
                                  }
                                  TextButton(onClick = { onOpenFile(file) }, modifier = Modifier.pointerCursor()) {
                                      Text(text = affordance(file.contentType))
                                  }
                                  TextButton(
                                      onClick = { state.{removeFile}(id, file.id) },
                                      modifier = Modifier.pointerCursor(),
                                  ) {
                                      Text(text = uiText(UiText.REMOVE))
                                  }
                              }
                          }
                      }
          """;

    /** Loads the attachment list when the detail screen opens. */
    private static final String LOAD_EFFECT_TEMPLATE = "\n    LaunchedEffect(id) { state.{loadFiles}(id) }\n";

    /** The noun a single-file member ends with. */
    private static final String FILE = "File";

    /** The heading of the unnamed attachment's section: the framework's own, already translated word. */
    private static final String DEFAULT_HEADING = "uiText(UiText.ATTACHMENTS)";

    /** The entity the attachment belongs to. */
    private final String entity;

    /** The attachment. */
    private final StoreFileConfig attachment;

    /** The client methods it is reached through. */
    private final AttachmentMethodNames methods;

    /** The qualifier its members are named with: empty for the unnamed attachment. */
    private final String qualifier;

    /**
     * Creates the section.
     *
     * @param entityName the entity's simple name.
     * @param uploadable the attachment, uploadable by clients.
     */
    ComposeAttachmentSection(final String entityName, final StoreFileConfig uploadable) {

        this.entity = Objects.requireNonNull(entityName, "entityName");
        this.attachment = Objects.requireNonNull(uploadable, "uploadable");
        this.methods = AttachmentMethodNames.of(uploadable);

        if (uploadable.isDefaultName()) {

            this.qualifier = "";
        } else {

            this.qualifier = Character.toUpperCase(uploadable.name().charAt(0)) + uploadable.name().substring(1);
        }
    }

    /**
     * The presentation-state properties holding the listing and where a change stands.
     *
     * @return the properties.
     */
    String stateProperties() {

        return names(STATE_PROPERTIES_TEMPLATE);
    }

    /**
     * The state holder's load, attach and remove intents.
     *
     * @return the intents.
     */
    String intents() {

        return names(INTENTS_TEMPLATE.replace("{listFiles}", methods.list())
            .replace("{uploadFile}", methods.upload())
            .replace("{deleteFile}", methods.delete()));
    }

    /**
     * The companion constant naming the media types the picker offers.
     *
     * @return the constant.
     */
    String acceptedTypesConstant() {

        // Rendered as Kotlin string literals so the list compiles as written. An attachment accepting any type
        // yields an empty list, which the picker reads as "offer everything".
        return names(
            ACCEPTED_TYPES_TEMPLATE.replace("{contentTypes}", KotlinLiterals.strings(attachment.contentTypes())));
    }

    /**
     * The detail screen's section listing the attachment's files, with its attach and remove controls.
     *
     * @return the section.
     */
    String screenSection() {

        return names(SCREEN_SECTION_TEMPLATE.replace("{heading}", heading()));
    }

    /**
     * The detail screen's effect loading the listing when it opens.
     *
     * @return the effect.
     */
    String loadEffect() {

        return names(LOAD_EFFECT_TEMPLATE);
    }

    private String heading() {

        if (qualifier.isEmpty()) {

            return DEFAULT_HEADING;
        }

        return "uiText(\""
            + TranslationTemplateWriter.fieldKey(entity, attachment.name())
            + "\", \""
            + FrontendViewModel.labelOf(attachment.name())
            + "\")";
    }

    private String names(final String template) {

        return template.replace("{files}", property("files"))
            .replace("{fileState}", property("fileState"))
            .replace("{loadFiles}", "load" + qualifier + "Files")
            .replace("{attachFile}", "attach" + qualifier + FILE)
            .replace("{removeFile}", "remove" + qualifier + FILE)
            .replace("{acceptedTypes}", acceptedTypes());
    }

    // The unnamed attachment keeps the plain name; a named one leads with its own: recordingFiles.
    private String property(final String plain) {

        if (qualifier.isEmpty()) {

            return plain;
        }

        return Character.toLowerCase(qualifier.charAt(0))
            + qualifier.substring(1)
            + Character.toUpperCase(plain.charAt(0))
            + plain.substring(1);
    }

    private String acceptedTypes() {

        if (qualifier.isEmpty()) {

            return "ACCEPTED_CONTENT_TYPES";
        }

        return qualifier.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT) + "_ACCEPTED_CONTENT_TYPES";
    }
}
