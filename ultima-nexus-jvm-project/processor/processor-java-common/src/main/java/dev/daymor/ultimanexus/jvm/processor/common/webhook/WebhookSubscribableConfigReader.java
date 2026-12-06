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

package dev.daymor.ultimanexus.jvm.processor.common.webhook;

import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@code @WebhookSubscribable} annotation into a neutral
 * configuration.
 *
 * <p>
 * Reading is separated from emission so the generators never see the
 * annotation model: what they consume is a
 * {@link WebhookSubscribableConfig}, which is the same whichever transport
 * or persistence backend ends up serving the registry.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSubscribableConfig config = WebhookSubscribableConfigReader.resolve(typeElement, messager);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookSubscribableConfig
 * @since  0.9.0
 */
public final class WebhookSubscribableConfigReader {

    /** The {@code @WebhookSubscribable} annotation FQN. */
    private static final String WEBHOOK_FQN = "dev.daymor.ultimanexus.jvm.annotation.WebhookSubscribable";

    /** The {@code @Events} annotation FQN the entity must also carry. */
    private static final String EVENTS_FQN = "dev.daymor.ultimanexus.jvm.annotation.Events";

    /** The {@code eventTypes} attribute name. */
    private static final String EVENT_TYPES_ATTR = "eventTypes";

    /** The {@code path} attribute name. */
    private static final String PATH_ATTR = "path";

    /** The {@code selfService} attribute name. */
    private static final String SELF_SERVICE_ATTR = "selfService";

    /** The text preceding the offending entity's name in the missing-events diagnostic. */
    private static final String MISSING_EVENTS_PREFIX
        = "@WebhookSubscribable requires the entity to publish domain events. Add @Events to ";

    /** The text following the offending entity's name in the missing-events diagnostic. */
    private static final String MISSING_EVENTS_SUFFIX = ", or remove @WebhookSubscribable: without events there is "
        + "nothing to deliver and every subscription would stay silent.";

    private WebhookSubscribableConfigReader() {

        // Not instantiable
    }

    /**
     * Resolves what a language-neutral declaration offers as managed webhooks.
     *
     * <p>
     * An entity offering webhooks without publishing domain events is
     * reported as an error: the registry would accept subscriptions no event
     * ever reaches, which fails silently at runtime and is far harder to
     * diagnose than a compile-time message.
     * </p>
     *
     * {@snippet :
     *
     * WebhookSubscribableConfig config = WebhookSubscribableConfigReader.resolve(sourceType, environment);
     * }
     *
     * @param  sourceType  the annotated declaration.
     * @param  environment the diagnostic sink, or {@code null} when reading
     *                     outside a processing round.
     * @return             the resolved configuration.
     */
    public static
        WebhookSubscribableConfig resolve(final SourceType sourceType, final @Nullable SourceEnvironment environment) {

        final Optional<SourceAnnotation> webhook = sourceType.annotation(WEBHOOK_FQN);

        if (webhook.isEmpty()) {

            return WebhookSubscribableConfig.disabled();
        }

        if (!sourceType.hasAnnotation(EVENTS_FQN) && environment != null) {

            final String message = MISSING_EVENTS_PREFIX + sourceType.qualifiedName() + MISSING_EVENTS_SUFFIX;
            environment.error(message, sourceType);
        }
        final SourceAnnotation annotation = webhook.get();
        return new WebhookSubscribableConfig(true, annotation.stringArrayValue(EVENT_TYPES_ATTR),
            annotation.stringValue(PATH_ATTR).orElse(""), annotation.booleanValue(SELF_SERVICE_ATTR).orElse(true));
    }
}
