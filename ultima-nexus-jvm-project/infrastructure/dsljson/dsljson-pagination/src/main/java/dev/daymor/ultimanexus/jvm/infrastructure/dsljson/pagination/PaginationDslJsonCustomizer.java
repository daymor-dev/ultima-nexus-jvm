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

package dev.daymor.ultimanexus.jvm.infrastructure.dsljson.pagination;

import com.dslplatform.json.DslJson;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.Base64CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorEncoder;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.CursorPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.KeyValueCursor;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;

/**
 * {@link DslJsonCustomizer} that installs hand-written writers for the
 * framework's pagination record types so DSL-JSON can serialise them
 * without depending on its runtime reflective analyser.
 *
 * <p>
 * {@code OffsetPage<T>} and {@code CursorPage<T>} carry generic
 * {@code List<T>} components whose element types are erased at
 * runtime. DSL-JSON 2.x's runtime analyser cannot synthesise a
 * writer for such records on its own and therefore fails with
 * {@code Unable to serialize provided object. Failed to find
 * serializer for: class OffsetPage}. This customizer registers
 * explicit {@link com.dslplatform.json.JsonWriter.WriteObject}s
 * for both page records and their nested page-request siblings, so
 * the engine always finds a serializer for them.
 * </p>
 *
 * <p>
 * Element-list values are written via the engine's own writers,
 * resolved per element at write time. That keeps the customizer
 * vendor-neutral about the actual entity / DTO classes the page
 * carries.
 * </p>
 *
 * {@snippet :
 *
 * DslJsonCustomizer customizer = new PaginationDslJsonCustomizer();
 *
 * customizer.customize(dslJson);
 * }
 *
 * @author Malcolm Rozé
 * @see    OffsetPage
 * @see    CursorPage
 * @since  0.9.0
 */
public final class PaginationDslJsonCustomizer implements DslJsonCustomizer {

    @Override
    public void customize(final DslJson<Object> dslJson) {

        final PageRequestWriter pageRequestWriter = new PageRequestWriter();
        dslJson.registerWriter(OffsetPageRequest.class, pageRequestWriter);
        dslJson.registerWriter(CursorPageRequest.class, pageRequestWriter);
        dslJson.registerWriter(PageRequest.class, pageRequestWriter);

        final CursorEncoder cursorEncoder = new Base64CursorEncoder();
        dslJson.registerWriter(KeyValueCursor.class, new KeyValueCursorWriter(dslJson, cursorEncoder));
        dslJson.registerWriter(PageRequest.Cursor.class, new KeyValueCursorWriter(dslJson, cursorEncoder));

        dslJson.registerWriter(OffsetPage.class, new OffsetPageWriter(dslJson, pageRequestWriter));
        dslJson.registerWriter(CursorPage.class,
            new CursorPageWriter(dslJson, pageRequestWriter, new KeyValueCursorWriter(dslJson, cursorEncoder)));
    }
}
