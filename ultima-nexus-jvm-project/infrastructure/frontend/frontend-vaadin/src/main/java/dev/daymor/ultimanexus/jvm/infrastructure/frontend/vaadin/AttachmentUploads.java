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

package dev.daymor.ultimanexus.jvm.infrastructure.frontend.vaadin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.function.Function;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.NativeLabel;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.router.AfterNavigationEvent;
import com.vaadin.flow.router.AfterNavigationObserver;
import com.vaadin.flow.server.streams.UploadHandler;
import com.vaadin.flow.server.streams.UploadMetadata;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.file.UploadedFile;
import dev.daymor.ultimanexus.jvm.application.contract.ui.FrontendAttachmentAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiEntityText;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiText;

/**
 * The uploads a record's form offers, one per attachment a person may add a file to.
 *
 * <p>
 * Added below a record's form, and shown only while an existing record is edited — a file belongs to a record,
 * and a record being created has no id yet: once navigation completes it reads the edited record's id from the
 * form it sits in. Each upload streams the file to a temporary file ({@link UploadHandler#toTempFile}), so memory
 * stays flat whatever its size, hands it to the entity's {@link FrontendAttachmentAccessor} — which checks the
 * declared types and size, runs the inspectors and derivations, and stores it — and deletes the temporary
 * file. The browser is told the accepted types and the size limit up front, so a wrong file is refused before
 * it is sent; the server checks both again. A refused file surfaces through the application's error handler
 * like any other failed action.
 * </p>
 *
 * {@snippet :
 *
 * add(new AttachmentUploads<>("Recording", attachments, UUID::fromString));
 * }
 *
 * @param  <I> the record's id type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public final class AttachmentUploads<I> extends VerticalLayout implements AfterNavigationObserver {

    /** Prefixes each upload's element id, followed by the attachment's name. */
    public static final String UPLOAD_ID_PREFIX = "un-upload-";

    /** What an attachment declaring no size limit carries as its limit. */
    private static final long UNBOUNDED = 0L;

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** The justification shared by the fields supplied at construction. */
    private static final String SUPPLIED
        = "The accessor and the id reader are non-serializable and are always supplied at construction.";

    /** The entity the attachments belong to, which names their translation keys. */
    private final String entity;

    /** Stores a file on an attachment. */
    @SuppressFBWarnings(value = "SE_TRANSIENT_FIELD_NOT_RESTORED", justification = SUPPLIED)
    private final transient FrontendAttachmentAccessor<I> accessor;

    /** Reads the record's id from the route parameter. */
    @SuppressFBWarnings(value = "SE_TRANSIENT_FIELD_NOT_RESTORED", justification = SUPPLIED)
    private final transient Function<String, I> idOf;

    /**
     * Creates the uploads of one entity's form, hidden until a record is edited.
     *
     * @param entity   the entity the attachments belong to.
     * @param accessor stores a file on an attachment.
     * @param idOf     reads the record's id from the route parameter.
     */
    public AttachmentUploads(
        final String entity, final FrontendAttachmentAccessor<I> accessor, final Function<String, I> idOf) {

        super();
        this.entity = entity;
        this.accessor = accessor;
        this.idOf = idOf;
        setVisible(false);
    }

    /**
     * Follows the form it sits in to the record now edited.
     *
     * @param event the completed navigation.
     */
    @Override
    public void afterNavigation(final AfterNavigationEvent event) {

        final AbstractEntityFormView<?> form = findAncestor(AbstractEntityFormView.class);

        if (form == null) {

            showFor(null);
            return;
        }
        showFor(form.editedId());
    }

    /**
     * Offers the uploads for the record being edited, or hides them while a record is created.
     *
     * @param editId the edited record's id as the route carries it, or {@code null} when creating.
     */
    public void showFor(final @Nullable String editId) {

        removeAll();
        setVisible(editId != null);

        if (editId == null) {

            return;
        }
        final I id = idOf.apply(editId);
        add(new H3(VaadinText.of(UiText.ATTACHMENTS)));

        for (final UiAttachment attachment: accessor.attachments()) {

            add(upload(id, attachment));
        }
    }

    private Component upload(final I id, final UiAttachment attachment) {

        final Upload upload
            = new Upload(UploadHandler.toTempFile((metadata, file) -> store(id, attachment, metadata, file)));
        upload.setId(UPLOAD_ID_PREFIX + attachment.name());

        if (!attachment.contentTypes().isEmpty()) {

            upload.setAcceptedMimeTypes(attachment.contentTypes().toArray(String[]::new));
        }

        if (attachment.maxBytes() > UNBOUNDED) {

            upload.setMaxFileSize((int) Math.min(attachment.maxBytes(), Integer.MAX_VALUE));
        }
        final NativeLabel label
            = new NativeLabel(VaadinText.resolve(UiEntityText.ofField(entity, attachment.name()), attachment.label()));
        label.setFor(upload);

        return new VerticalLayout(label, upload);
    }

    // The built-in handlers call back on the UI thread, so the notification is shown directly; the temporary
    // file is the application's to delete, whether the attachment took the file or refused it.
    private void store(final I id, final UiAttachment attachment, final UploadMetadata metadata, final File file)
        throws IOException {

        try {

            accessor.attach(id, attachment.name(), new UploadedFile(metadata.fileName(), metadata.contentType(),
                file.length(), () -> Files.newInputStream(file.toPath())));
            Notification.show(VaadinText.of(UiText.FILE_ADDED) + ": " + metadata.fileName());
        } finally {

            Files.deleteIfExists(file.toPath());
        }
    }
}
