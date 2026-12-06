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
 * Renders what an entity's picture adds to its generated Compose screens: a thumbnail leading every list
 * row, and on the detail screen the picture itself with the control that replaces it.
 *
 * <p>
 * The pictures are drawn by the runtime's {@code RenditionImage} from the state holder's loader, so a
 * screen fetches the rendition fitting the size it draws at and nothing larger. The replace control is
 * the runtime's {@code ImageAttachControl}: it frames a chosen image to the declared shape on the device
 * and sends only the confirmed crop, or sends the image as chosen when the declaration keeps each image's
 * own shape or the device cannot decode it. The rendition set itself is derived by the server, so no
 * screen offers to upload to it.
 * </p>
 *
 * {@snippet :
 *
 * ComposeImageSection section = new ComposeImageSection(storeFiles.firstImageRenditionSet().orElse(null));
 *
 * String detail = section.detail();
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeImageState
 * @since  0.9.0
 */
final class ComposeImageSection {

    /**
     * The detail screen's picture section.
     *
     * <p>
     * A missing image codec is said once, here, rather than left as an empty frame: a frame with nothing
     * in it reads as a record without a picture. The replace control is gated like the other write
     * actions of the screen, because sending a picture writes the record.
     * </p>
     */
    private static final String DETAIL_TEMPLATE
        = """

                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                          Text(text = uiText(UiText.IMAGE), style = MaterialTheme.typography.titleSmall)
                          RenditionImage(
                              images = state.images,
                              id = id,
                              size = 240.dp,
                              aspect = {entity}ScreenState.IMAGE_ASPECT,
                              contentDescription = uiText("{titleKey}", "{title}"),
                          )
                          if (LocalImageCodec.current == null) {
                              Text(
                                  text = uiText(UiText.IMAGES_UNSUPPORTED),
                                  style = MaterialTheme.typography.bodySmall,
                                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                              )
                          }
                          if (viewer.canPerform({writeRoles}){ownedGate}) {
                              ImageAttachControl(
                                  picker = picker,
                                  contentTypes = {entity}ScreenState.IMAGE_CONTENT_TYPES,
                                  aspect = {entity}ScreenState.IMAGE_ASPECT,
                                  busy = current.imageState == FileState.Busy,
                                  onUpload = { upload, _ -> state.attachImage(id, upload) },
                              )
                          }
                          (current.imageState as? FileState.Failed)?.let { failed ->
                              Text(
                                  text = failed.message(),
                                  style = MaterialTheme.typography.bodySmall,
                                  color = MaterialTheme.colorScheme.error,
                              )
                          }
                      }
          """;

    /** The thumbnail leading a table-layout row, described by the value the row is known by. */
    private static final String TABLE_LEADING_TEMPLATE = "\n"
        + "                        leadingContent = { item.id?.let { rowId -> RenditionImage(images = state.images, "
        + "id = rowId, size = 48.dp, aspect = {entity}ScreenState.IMAGE_ASPECT, contentDescription = {headline}) } },";

    /** The picture heading a card-layout row. */
    private static final String CARD_LEADING_TEMPLATE = "item.id?.let { rowId -> RenditionImage(images = state.images, "
        + "id = rowId, size = 96.dp, aspect = {entity}ScreenState.IMAGE_ASPECT, contentDescription = {headline}) }";

    /** The placeholder for the expression the row is known by. */
    private static final String HEADLINE_KEY = "{headline}";

    /** The runtime imports the pictures add to the screens. */
    private static final String IMPORTS_TEMPLATE = """

                                                   import {runtime}.ImageAttachControl
                                                   import {runtime}.LocalImageCodec
                                                   import {runtime}.RenditionImage\
                                                   """;

    /** The entity's picture, or {@code null} when it declares none. */
    private final @Nullable ImageRenditionSet images;

    /**
     * Creates the renderer for one entity.
     *
     * @param images the entity's picture, or {@code null} when it declares none.
     */
    ComposeImageSection(final @Nullable ImageRenditionSet images) {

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
     * The detail screen's picture section, its placeholders substituted by the detail screen.
     *
     * @return the section, or empty.
     */
    String detail() {

        return GeneratedFragments.onlyIf(applies(), DETAIL_TEMPLATE);
    }

    /**
     * The thumbnail leading a table-layout row.
     *
     * @param  headline the expression the row is known by, which describes its picture.
     * @return          the {@code leadingContent} argument, or empty.
     */
    String tableLeading(final String headline) {

        return GeneratedFragments.onlyIf(applies(), TABLE_LEADING_TEMPLATE.replace(HEADLINE_KEY, headline));
    }

    /**
     * The picture heading a card-layout row.
     *
     * @param  headline the expression the row is known by, which describes its picture.
     * @return          the statement, or empty.
     */
    String cardLeading(final String headline) {

        return GeneratedFragments.onlyIf(applies(), CARD_LEADING_TEMPLATE.replace(HEADLINE_KEY, headline));
    }

    /**
     * The runtime imports the pictures add to the screens.
     *
     * @return the imports, each on its own line after a leading line break, or empty.
     */
    String imports() {

        return GeneratedFragments.onlyIf(applies(),
            IMPORTS_TEMPLATE.replace(ComposeStateGenerator.RUNTIME_KEY, ComposeStateGenerator.RUNTIME_PACKAGE));
    }
}
