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

import java.io.Serializable;

import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSource;

/**
 * Where a resolver finds the application's message bundles.
 *
 * <p>
 * An indirection rather than the {@link MessageSource} itself, because a resolver
 * is held by a Vaadin listener and a Vaadin listener is serialized whenever a
 * session is persisted or moved between nodes. A live Spring bean cannot travel
 * in one, so holding the bean directly would deserialize a session whose resolver
 * silently had no bundles.
 * </p>
 *
 * <p>
 * Returning {@code null} is a supported answer, not a failure: it is what a
 * deserialized session sees before its context is available, and the resolver
 * then renders the framework's built-in wording rather than throwing.
 * </p>
 *
 * {@snippet :
 *
 * final UiTextBundles bundles = () -> messageSource;
 * }
 *
 * @author Malcolm Rozé
 * @see    MessageSourceUiTextResolver
 * @since  0.9.0
 */
@FunctionalInterface
public interface UiTextBundles extends Serializable {

    /**
     * The bundles to resolve a key against, or {@code null} when none are
     * reachable.
     *
     * @return the message source, or {@code null}.
     */
    @Nullable
    MessageSource messageSource();
}
