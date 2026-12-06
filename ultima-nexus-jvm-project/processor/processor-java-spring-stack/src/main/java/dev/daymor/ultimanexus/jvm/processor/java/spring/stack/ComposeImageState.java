/*
 * Copyright (C) 2026 daymor.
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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.storefile.ImageRenditionSet;

/**
 * Renders what an entity's picture adds to its generated Compose state holder: the loader its
 * renditions are drawn through, the intent that sends a new picture, and the declaration the screens
 * frame and filter by.
 *
 * <p>
 * The renditions are read through the generated client like every other download, so each request
 * carries the same credential and is re-authenticated the same way; nothing here builds an address by
 * hand. The variant names, the accepted types and the shape all come from the declaration, so a screen
 * never asks for a rendition the server does not store, nor offers a type the server refuses.
 * </p>
 *
 * {@snippet :
 *
 * ComposeImageState images = new ComposeImageState(storeFiles.firstImageRenditionSet().orElse(null));
 *
 * String intents = images.intents();
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStateGenerator
 * @since  0.9.0
 */
final class ComposeImageState {

    /** The presentation-state property reporting where sending a picture stands. */
    private static final String UI_STATE_PROPERTY = "    val imageState: FileState = FileState.Idle,\n";

    /** The loader the screens draw the record's picture through. */
    private static final String HOLDER_PROPERTY_TEMPLATE
        = """


              /** The record's picture, loaded from its renditions and forgotten when a new one is sent. */
              public val images: RenditionImages = RenditionImages(IMAGE_VARIANTS) { id, variant ->
                  client.{downloadVariant}(id, {client}.{variantType}.fromWireName(variant)) { stream ->
                      stream.readAllBytes()
                  }
              }
          """.stripTrailing();

    /**
     * The intent sending a new picture.
     *
     * <p>
     * The held picture is forgotten only once the server has answered: every rendition is made before
     * the upload is answered, so the next draw fetches the new picture rather than the one it replaced.
     * </p>
     */
    private static final String INTENTS_TEMPLATE
        = """

              // Forgotten only once the server answered: its renditions exist by then, so the next draw
              // fetches the new picture rather than the one it replaced.
              public fun attachImage(id: String, upload: KmpFileUpload) {
                  mutableState.update { it.copy(imageState = FileState.Busy) }
                  scope.launch {
                      try {
                          client.{uploadSource}(id, upload)
                          images.forget(id)
                          mutableState.update { it.copy(imageState = FileState.Idle) }
                      } catch (failure: KmpClientException) {
                          mutableState.update { it.copy(imageState = FileState.Failed(failure.failure)) }
                      }
                  }
              }
          """;

    /** The declaration the screens draw, filter and frame by. */
    private static final String COMPANION_MEMBERS_TEMPLATE
        = """

                  /** The sizes the server renders the record's picture at. */
                  public val IMAGE_VARIANTS: List<RenditionVariant> = listOf(
          {variants}        )

                  /** The image types the record's picture may be chosen from. */
                  public val IMAGE_CONTENT_TYPES: List<String> =
                      listOf({contentTypes})

                  /** The shape the picture is framed to before it is sent; `null` keeps each image's own. */
                  public val IMAGE_ASPECT: CropAspect? = {aspect}
          """;

    /** One declared rendition. */
    private static final String VARIANT_TEMPLATE = "            RenditionVariant({size}, \"{name}\"),\n";

    /** The imports the picture adds to the state holder. */
    private static final String IMPORTS_TEMPLATE = """
                                                   import {clientRuntime}.KmpFileUpload
                                                   import {clientRuntime}.readAllBytes
                                                   import {runtime}.CropAspect
                                                   {fileStateImport}import {runtime}.RenditionImages
                                                   import {runtime}.RenditionVariant
                                                   """;

    /** The state import, needed here only when no attachment section imported it already. */
    private static final String FILE_STATE_IMPORT = "import {runtime}.FileState\n";

    /** The entity's picture, or {@code null} when it declares none. */
    private final @Nullable ImageRenditionSet images;

    /**
     * Creates the renderer for one entity.
     *
     * @param images the entity's picture, or {@code null} when it declares none.
     */
    ComposeImageState(final @Nullable ImageRenditionSet images) {

        this.images = images;
    }

    /**
     * Whether the entity has a picture.
     *
     * @return {@code true} when it declares image renditions.
     */
    boolean applies() {

        return images != null;
    }

    /**
     * The presentation-state property reporting where sending a picture stands.
     *
     * @return the property line, or empty.
     */
    String uiStateProperty() {

        return GeneratedFragments.onlyIf(applies(), UI_STATE_PROPERTY);
    }

    /**
     * The rendition loader the holder exposes.
     *
     * @return the property, or empty.
     */
    String holderProperty() {

        if (images == null) {

            return "";
        }
        final AttachmentMethodNames names = AttachmentMethodNames.of(images.renditions());

        return HOLDER_PROPERTY_TEMPLATE.replace("{downloadVariant}", names.downloadVariant())
            .replace("{variantType}", names.variantType());
    }

    /**
     * The intent sending a new picture.
     *
     * @return the intent, or empty.
     */
    String intents() {

        if (images == null) {

            return "";
        }
        return INTENTS_TEMPLATE.replace("{uploadSource}", AttachmentMethodNames.of(images.source()).upload());
    }

    /**
     * The companion members declaring the picture.
     *
     * @return the members, or empty.
     */
    String companionMembers() {

        if (images == null) {

            return "";
        }
        final StringBuilder variants = new StringBuilder(64);

        for (final ImageRenditionSet.Variant variant: images.variants()) {

            variants.append(
                VARIANT_TEMPLATE.replace("{size}", String.valueOf(variant.size())).replace("{name}", variant.name()));
        }
        return COMPANION_MEMBERS_TEMPLATE.replace("{variants}", variants.toString())
            .replace("{contentTypes}", KotlinLiterals.strings(images.source().contentTypes()))
            .replace("{aspect}", aspect());
    }

    /**
     * The imports the picture adds to the state holder.
     *
     * @param  fileStateImported whether the attachment section already imports {@code FileState}.
     * @return                   the imports, or empty.
     */
    String imports(final boolean fileStateImported) {

        if (!applies()) {

            return "";
        }
        return IMPORTS_TEMPLATE
            .replace("{fileStateImport}", GeneratedFragments.onlyIf(!fileStateImported, FILE_STATE_IMPORT))
            .replace(ComposeStateGenerator.CLIENT_RUNTIME_KEY, ComposeStateGenerator.CLIENT_RUNTIME_PACKAGE)
            .replace(ComposeStateGenerator.RUNTIME_KEY, ComposeStateGenerator.RUNTIME_PACKAGE);
    }

    private String aspect() {

        if (images == null || images.aspectWidth() == 0) {

            return "null";
        }
        return "CropAspect(" + images.aspectWidth() + ", " + images.aspectHeight() + ')';
    }
}
