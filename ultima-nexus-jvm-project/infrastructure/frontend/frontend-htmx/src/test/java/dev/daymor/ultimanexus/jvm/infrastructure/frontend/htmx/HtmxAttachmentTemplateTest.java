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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the uploads the shipped templates offer for an existing record: the edit page loads the uploads
 * partial, which holds one multipart form per attachment, telling the browser what it accepts, and posting to
 * the attachment's upload route; and the edit page names the file just added.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HtmxAttachmentTemplateTest {

    /** The uploads partial the edit page loads. */
    private static final String ATTACHMENTS_TEMPLATE = "ultima-nexus-frontend/attachments";

    /** The uploads fragment within it. */
    private static final String ATTACHMENTS_FRAGMENT = "attachments";

    /** The form page. */
    private static final String FORM_TEMPLATE = "ultima-nexus-frontend/form";

    /** The form page's content, selected so the surrounding layout is not resolved. */
    private static final String FORM_CONTENT_FRAGMENT = "formContent";

    /** The attachment the fixtures offer. */
    private static final String LABEL = "label";

    /** The label it is shown under. */
    private static final String LABEL_SHOWN = "Label";

    /** Where the uploads are posted, relative so no servlet context is needed to resolve it. */
    private static final String UPLOAD_PATH = "ui/parcels/7/attachments";

    @Test
    void shouldOfferMultipartUploadPerAttachment() {

        final String html
            = render(List.of(new UiAttachment(LABEL, LABEL_SHOWN, List.of("application/pdf", "image/png"), 0L)));

        assertThat(html).contains("enctype=\"multipart/form-data\"", "action=\"ui/parcels/7/attachments/label\"",
            "id=\"un-upload-label\"", "type=\"file\"", "name=\"file\"", "accept=\"application/pdf,image/png\"",
            ">Label<", ">Add<");
    }

    @Test
    void shouldNameTheFileJustAddedAndLoadTheUploadsOnTheEditPage() {

        final Context context = new Context();
        context.setVariable("title", "Parcels");
        context.setVariable("basePath", "ui/parcels");
        context.setVariable("action", "ui/parcels/7");
        context.setVariable("fields", List.of());
        context.setVariable("unFileAdded", "notice.pdf");
        context.setVariable("unAttachmentsPath", UPLOAD_PATH);

        final String html = ShippedTemplates.engine().process(FORM_TEMPLATE, Set.of(FORM_CONTENT_FRAGMENT), context);

        assertThat(html).contains("File added", "<strong>notice.pdf</strong>", "hx-get=\"ui/parcels/7/attachments\"",
            "hx-trigger=\"load\"");
    }

    @Test
    void shouldRenderNothingWithoutAttachments() {

        assertThat(render(List.of())).doesNotContain("un-upload");
    }

    private static String render(final List<UiAttachment> attachments) {

        final Context context = new Context();
        context.setVariable("unAttachments", attachments);
        context.setVariable("unUploadPath", UPLOAD_PATH);

        return ShippedTemplates.engine().process(ATTACHMENTS_TEMPLATE, Set.of(ATTACHMENTS_FRAGMENT), context);
    }
}
