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

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.link.JoinFactory;
import dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink;
import dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

/**
 * Stub {@link InputPortLink} implementation that records the
 * arguments each vocabulary method receives and answers
 * {@code existsLink} from a configurable flag. The optional
 * {@code linkFaultRef} field, when non-{@code null}, is thrown from
 * {@link #link} to exercise port-side failure propagation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingInputPortLink
    implements InputPortLink<TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<String>, String> {

    /** Owner argument captured by {@link #link}; {@code null} until first call. */
    private final AtomicReference<@Nullable TestIdentifiable<Integer>> linkedOwnerRef = new AtomicReference<>();

    /** Target argument captured by {@link #link}; {@code null} until first call. */
    private final AtomicReference<@Nullable TestIdentifiable<Integer>> linkedTargetRef = new AtomicReference<>();

    /** Key argument captured by {@link #unlink}; {@code null} until first call. */
    private final AtomicReference<@Nullable String> unlinkedKeyRef = new AtomicReference<>();

    /** Key argument captured by {@link #existsLink}; {@code null} until first call. */
    private final AtomicReference<@Nullable String> existsKeyRef = new AtomicReference<>();

    /** Configurable answer returned by {@link #existsLink}. */
    private final AtomicBoolean existsAnswerRef = new AtomicBoolean();

    /** Optional fault thrown by {@link #link}; {@code null} disables fault injection. */
    private final AtomicReference<@Nullable IllegalStateException> linkFaultRef = new AtomicReference<>();

    @Override
    @Nullable
    public
        OutputPortLink<TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<String>, String>
        getOutputPortLink() {

        return null;
    }

    @Override
    public
        JoinFactory<TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<String>> getJoinFactory() {

        return (owner, target) -> new TestIdentifiable<>(owner.id() + ":" + target.id());
    }

    @Override
    public void link(final TestIdentifiable<Integer> owner, final TestIdentifiable<Integer> target) {

        final IllegalStateException fault = linkFaultRef.get();

        if (fault != null) {

            throw fault;
        }
        linkedOwnerRef.set(owner);
        linkedTargetRef.set(target);
    }

    @Override
    public void unlink(final String key) {

        unlinkedKeyRef.set(key);
    }

    @Override
    public boolean existsLink(final String key) {

        existsKeyRef.set(key);
        return existsAnswerRef.get();
    }

    @Nullable
    TestIdentifiable<Integer> linkedOwner() {

        return linkedOwnerRef.get();
    }

    @Nullable
    TestIdentifiable<Integer> linkedTarget() {

        return linkedTargetRef.get();
    }

    @Nullable
    String unlinkedKey() {

        return unlinkedKeyRef.get();
    }

    @Nullable
    String existsKey() {

        return existsKeyRef.get();
    }

    void setExistsAnswer(final boolean answer) {

        existsAnswerRef.set(answer);
    }

    void setLinkFault(final IllegalStateException fault) {

        linkFaultRef.set(fault);
    }
}
