/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.gateway.config;

import java.time.Period;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import ee.geckosolutions.mra.common.platform.http.SecuredServiceProperties;

import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.http.HttpMethod;

@Getter
@Setter
@ConfigurationProperties(value = "application")
public class ApplicationProperties {

    private final InternalServices internalServices = new InternalServices();
    private final Api api = new Api();
    private final Security security = new Security();

    @Getter
    @Setter
    public static class InternalServices {

        private final FeatureService featureService = new FeatureService();
        private final CoreService coreService = new CoreService();

        @Getter
        @Setter
        public static class FeatureService implements SecuredServiceProperties {

            private String baseUrl;
            private @Nullable String bundle;
            private String username;
            private String password;

            @Override
            public Optional<String> getBundle() {
                return Optional.ofNullable(bundle);
            }

        }

        @Getter
        @Setter
        public static class CoreService implements SecuredServiceProperties {

            private String baseUrl;
            private @Nullable String bundle;
            private String username;
            private String password;

            @Override
            public Optional<String> getBundle() {
                return Optional.ofNullable(bundle);
            }

        }

    }

    @Getter
    @Setter
    public static class Api {

        private final List<DeprecatedEndpoint> deprecatedEndpoints = new ArrayList<>();
        private Period deprecationSunsetPeriod = Period.parse("P6M");

    }

    public record DeprecatedEndpoint(String pathTemplate, Set<HttpMethod> methods, ZonedDateTime deprecationDate,
            @Nullable ZonedDateTime sunsetDate, @Nullable String successorLink) {
    }

    @Getter
    @Setter
    public static class Security {

        private final Cors cors = new Cors();
        private String realmName;

        @Getter
        @Setter
        public static class Cors {

            private Set<String> allowedOrigins = new HashSet<>();

        }

    }

}
