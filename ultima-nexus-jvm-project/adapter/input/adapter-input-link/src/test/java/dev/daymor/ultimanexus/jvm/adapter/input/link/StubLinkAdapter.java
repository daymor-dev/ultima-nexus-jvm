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

package dev.daymor.ultimanexus.jvm.adapter.input.link;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.link.LinkRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

/**
 * Production-shaped {@link InputAdapterLink} implementation
 * exercised by {@link InputAdapterLinkTest}. The full bundle of
 * pipelines is supplied at construction so individual tests can
 * swap in a faulting stage without touching production code.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StubLinkAdapter
    implements InputAdapterLink<LinkParams, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
        TestIdentifiable<String>, String, String> {

    /** Backing input port the adapter delegates to. */
    private final InputPortLink<TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<String>,
        String> port;

    /** Bundle of {@link Adaptable} pipelines used by every vocabulary method. */
    private final Pipelines pipelines;

    StubLinkAdapter(
        final InputPortLink<TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<String>,
            String> port,
        final Pipelines pipelines) {

        this.port = port;
        this.pipelines = pipelines;
    }

    @Override
    public
        InputPortLink<TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<String>, String>
        getInputPortLink() {

        return port;
    }

    @Override
    public
        Adaptable<LinkParams, LinkRequest<TestIdentifiable<Integer>, TestIdentifiable<Integer>, String>, String>
        linkInputAdapters() {

        return pipelines.linkInput();
    }

    @Override
    public Adaptable<Void, String, String> linkOutputAdapters() {

        return pipelines.linkOutput();
    }

    @Override
    public Adaptable<LinkParams, String, String> unlinkInputAdapters() {

        return pipelines.unlinkInput();
    }

    @Override
    public Adaptable<Void, String, String> unlinkOutputAdapters() {

        return pipelines.unlinkOutput();
    }

    @Override
    public Adaptable<LinkParams, String, String> existsLinkInputAdapters() {

        return pipelines.existsInput();
    }

    @Override
    public Adaptable<Boolean, String, String> existsLinkOutputAdapters() {

        return pipelines.existsOutput();
    }
}
