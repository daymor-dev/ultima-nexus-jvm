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

import com.squareup.javapoet.JavaFile;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AiDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.NotificationDirective;

/**
 * Emits the output adapter of an entity whose backend holds no relational store: a message producer, an HTTP
 * client, an AI model or a notification channel.
 *
 * <p>
 * The adapter stands in for the persistence layer, so the stack generation asks it only when no relational
 * adapter was emitted. Split from {@link StackGenerators} because it is a cohesive group of its own: one
 * generator per backend kind, chosen from the adapter plan.
 * </p>
 *
 * {@snippet :
 *
 * boolean emitted = new StoreFreeOutputStack(metadata, processorName).appendTo(sink, adapterPlan);
 * }
 *
 * @param  metadata      the entity metadata.
 * @param  processorName the processor name stamped into the generated sources.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
record StoreFreeOutputStack(EntityMetadata metadata, String processorName) {

    /**
     * Appends the store-free output adapter the adapter plan asks for.
     *
     * @param  sink        the destination list of Java files.
     * @param  adapterPlan the entity's adapter plan.
     * @return             {@code true} when an adapter was appended; {@code false} when the entity has a
     *                     relational store or its backend kind has no store-free adapter.
     */
    boolean appendTo(final List<JavaFile> sink, final AdapterPlan adapterPlan) {

        if (adapterPlan.hasRelationalStore()) {

            return false;
        }

        final List<JavaFile> storeFreeAdapter = storeFreeOutputAdapter(adapterPlan);

        if (storeFreeAdapter.isEmpty()) {

            return false;
        }
        sink.addAll(storeFreeAdapter);
        return true;
    }

    private List<JavaFile> storeFreeOutputAdapter(final AdapterPlan adapterPlan) {

        final List<JavaFile> adapter;

        if (adapterPlan.hasMessagingOutput()) {

            adapter = new MessagingOutputAdapterGenerator(metadata, processorName).generate();
        } else if (adapterPlan.hasReactiveMessagingOutput()) {

            adapter = new ReactiveMessagingOutputAdapterGenerator(metadata, processorName).generate();
        } else if (adapterPlan.hasHttpOutput()) {

            adapter = new HttpClientOutputAdapterGenerator(metadata, processorName, httpService(adapterPlan),
                httpPath(adapterPlan)).generate();
        } else if (adapterPlan.hasReactiveHttpOutput()) {

            adapter = new ReactiveHttpClientOutputAdapterGenerator(metadata, processorName, httpService(adapterPlan),
                httpPath(adapterPlan)).generate();
        } else if (adapterPlan.hasStoreFreeAi()) {

            adapter = new AiOutputAdapterGenerator(metadata, processorName, aiDirective(adapterPlan)).generate();
        } else if (adapterPlan.hasNotificationOutput()) {

            adapter
                = new NotificationOutputAdapterGenerator(metadata, processorName, notificationDirective(adapterPlan))
                    .generate();
        } else {

            adapter = List.of();
        }
        return adapter;
    }

    private static AiDirective aiDirective(final AdapterPlan adapterPlan) {

        final AiDirective directive = adapterPlan.aiDirective();

        if (directive == null) {

            throw new IllegalStateException("AI output adapter requires a @CallAi directive");
        }
        return directive;
    }

    private static NotificationDirective notificationDirective(final AdapterPlan adapterPlan) {

        final NotificationDirective directive = adapterPlan.notificationDirective();

        if (directive == null) {

            throw new IllegalStateException("Notification output adapter requires a @SendNotification directive");
        }
        return directive;
    }

    private static String httpService(final AdapterPlan adapterPlan) {

        final String service = adapterPlan.httpService();

        if (service == null) {

            return "";
        }
        return service;
    }

    private static String httpPath(final AdapterPlan adapterPlan) {

        final String path = adapterPlan.httpPath();

        if (path == null) {

            return "";
        }
        return path;
    }
}
