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

package dev.daymor.ultimanexus.jvm.processor.java.spring.notification;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.annotation.NotificationChannel;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.NotificationDirective;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ai.PromptTemplateRenderer;

/**
 * Renders a {@code @SendNotification} directive into the JavaPoet expression
 * that builds a neutral {@code Notification} from an entity instance.
 *
 * <p>
 * Shared by the two places a declared send is emitted — the store-free
 * notification output adapter, where the send replaces persistence, and the
 * store-keeping service weave, where it runs after the write commits — so
 * both legs render an identical notification from the same directive and
 * cannot drift apart.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock notification = NotificationSendRenderer.render(directive, NotificationChannel.MAIL, "model");
 * // -> Notification.builder(NotificationChannel.MAIL, model.getEmail()).subject("Alert").textBody(...).build()
 * }
 *
 * @author Malcolm Rozé
 * @see    NotificationDirective
 * @since  0.9.0
 */
@Internal
public final class NotificationSendRenderer {

    /** Metadata key carrying the declared logical template name. */
    private static final String TEMPLATE_KEY = "template";

    private NotificationSendRenderer() {

        // Not instantiable
    }

    /**
     * Returns the notification port type the generated service injects to send
     * a declared notification.
     *
     * @return the notification port type.
     */
    public static ClassName portType() {

        return SpringNotificationClassNames.NOTIFICATION_PORT;
    }

    /**
     * Renders the {@code Notification.builder(...)} expression for one channel.
     *
     * @param  directive the neutral {@code @SendNotification} reading.
     * @param  channel   the channel this send targets.
     * @param  source    the model variable the templates render from.
     * @return           the notification-building expression.
     */
    public static CodeBlock render(
        final NotificationDirective directive, final NotificationChannel channel, final String source) {

        final CodeBlock.Builder expression = CodeBlock.builder()
            .add("$T.builder($T.$L, $L)", SpringNotificationClassNames.NOTIFICATION,
                SpringNotificationClassNames.NOTIFICATION_CHANNEL, channel.name(),
                PromptTemplateRenderer.render(directive.to(), source));

        if (!directive.subject().isEmpty()) {

            expression.add(".subject($L)", PromptTemplateRenderer.render(directive.subject(), source));
        }
        expression.add(".textBody($L)", PromptTemplateRenderer.render(bodyTemplate(directive), source));

        if (!directive.template().isEmpty()) {

            expression.add(".metadata($S, $S)", TEMPLATE_KEY, directive.template());
        }
        return expression.add(".build()").build();
    }

    /**
     * Appends one deferred send per declared channel, in declaration order, so
     * a store-keeping write notifies only once its transaction commits — a
     * message, unlike a database row, cannot be taken back.
     *
     * @param body              the method body being built.
     * @param metadata          the entity metadata carrying the directive.
     * @param source            the persisted model variable the templates
     *                          render from.
     * @param afterCommitField  the field name of the injected after-commit
     *                          runner.
     * @param notificationField the field name of the injected notification
     *                          port.
     */
    public static void appendDeferredSend(
        final CodeBlock.Builder body, final EntityMetadata metadata, final String source, final String afterCommitField,
        final String notificationField) {

        final NotificationDirective directive = directiveOf(metadata);

        for (final NotificationChannel channel: directive.channels()) {

            body.addStatement("$N.run(() -> $N.notify($L))", afterCommitField, notificationField,
                render(directive, channel, source));
        }
    }

    private static NotificationDirective directiveOf(final EntityMetadata metadata) {

        final NotificationDirective directive = metadata.adapterPlan().notificationDirective();

        if (directive == null) {

            throw new IllegalStateException("Notification send requires a @SendNotification directive");
        }
        return directive;
    }

    /**
     * Falls back to the logical template name when no inline body is declared,
     * so a template-only send still carries a body a backend without template
     * support can deliver.
     *
     * @param  directive the neutral {@code @SendNotification} reading.
     * @return           the body template to render.
     */
    private static String bodyTemplate(final NotificationDirective directive) {

        if (directive.body().isEmpty()) {

            return directive.template();
        }
        return directive.body();
    }
}
