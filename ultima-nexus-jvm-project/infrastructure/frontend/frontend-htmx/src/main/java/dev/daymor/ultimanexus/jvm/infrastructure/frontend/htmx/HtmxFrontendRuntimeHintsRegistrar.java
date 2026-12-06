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

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceRegistryView;
import dev.daymor.ultimanexus.jvm.application.contract.saga.SagaStatusView;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAppearance;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiAttachment;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildField;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiChildRow;

/**
 * Registers the framework's own templates, stylesheet and text bundle so they
 * survive into a native image.
 *
 * <p>
 * All three are resolved by name at request time — Thymeleaf builds a template
 * path from a view name, and the text bundle is resolved through a message
 * basename. A native image includes only the resources it is told about, and a
 * path assembled at runtime is invisible to the closed-world analysis, so
 * without these hints the pages render as a template-not-found error in an
 * image built from an application that works on the JVM.
 * </p>
 *
 * <p>
 * The templates also read a few objects the framework puts in the model — a
 * navigation entry, an appearance choice, an attachment offered for upload, a
 * row's picture, a saga or service-registry entry — through Thymeleaf's
 * expression language, which calls their public methods reflectively — a
 * record's accessors and helpers such as an attachment's {@code accept} value.
 * Their public methods are registered, so a page reads the same values in a
 * native image as on the JVM; every other value a template reads is a
 * {@code Map}.
 * </p>
 *
 * <p>
 * The framework's own resources only. An application's templates are its own to
 * declare: they live under a path the framework does not choose, and Spring
 * Boot's AOT processing already contributes the conventional locations.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HtmxFrontendRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    /** The objects in the model whose methods the templates call. */
    private static final List<Class<?>> TEMPLATE_READS
        = List.of(HtmxNavEntry.class, UiAppearance.class, UiAttachment.class, UiChildField.class, UiChildRow.class,
            HtmxChildrenView.class, HtmxThumbnail.class, SagaStatusView.Entry.class, ServiceRegistryView.Entry.class);

    /** Every framework template, whatever the view name resolves to. */
    private static final String TEMPLATES = "templates/ultima-nexus-frontend/*.html";

    /** The stylesheet the layout links. */
    private static final String STYLESHEET = "static/ultima-nexus-frontend/structure.css";

    /**
     * The text bundle and its translations.
     *
     * <p>
     * A pattern rather than the bare file: a locale-specific bundle is a
     * sibling file with a language suffix, and registering only the default
     * would leave a localised application falling back to English in a native
     * image while working on the JVM.
     * </p>
     */
    private static final String MESSAGES = "ultima-nexus-messages*.properties";

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.resources().registerPattern(TEMPLATES).registerPattern(STYLESHEET).registerPattern(MESSAGES);

        for (final Class<?> read: TEMPLATE_READS) {

            hints.reflection().registerType(read, MemberCategory.INVOKE_PUBLIC_METHODS);
        }
    }
}
