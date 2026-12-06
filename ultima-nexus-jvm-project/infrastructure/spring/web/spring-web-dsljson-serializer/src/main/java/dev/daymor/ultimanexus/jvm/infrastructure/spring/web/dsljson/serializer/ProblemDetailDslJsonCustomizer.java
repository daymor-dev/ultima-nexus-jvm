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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.dsljson.serializer;

import com.dslplatform.json.DslJson;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.infrastructure.dsljson.serializer.DslJsonCustomizer;

/**
 * {@link DslJsonCustomizer} that registers {@link ProblemDetail}
 * reader and writer with a DSL-JSON instance.
 *
 * <p>
 * Expose this customizer as a Spring bean so that the DSL-JSON
 * runtime can serialize and deserialize RFC 9457 problem-detail
 * responses. It registers a {@link ProblemDetailWriter} and a
 * {@link ProblemDetailReader} for the {@link ProblemDetail} type.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * public DslJsonCustomizer problemDetailCustomizer() {
 *
 *     return new ProblemDetailDslJsonCustomizer();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ProblemDetailDslJsonCustomizer implements DslJsonCustomizer {

    @Override
    public void customize(final DslJson<Object> dslJson) {

        dslJson.registerReader(ProblemDetail.class, new ProblemDetailReader());
        dslJson.registerWriter(ProblemDetail.class, new ProblemDetailWriter());
    }
}
