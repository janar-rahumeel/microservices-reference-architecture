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
package ee.geckosolutions.mra.feature.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import ee.geckosolutions.mra.common.platform.http.SecuredServiceProperties;
import ee.geckosolutions.mra.common.platform.web.security.ServerCredential;
import ee.geckosolutions.mra.common.platform.web.security.Sha256Hash;

import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Validated
@ConfigurationProperties(value = "application")
public class ApplicationProperties {

    @Valid
    private final InternalServices internalServices = new InternalServices();

    @Valid
    private final Security security = new Security();

    @Getter
    @Setter
    public static class InternalServices {

        @Valid
        private final CoreService coreService = new CoreService();

        @Getter
        @Setter
        public static class CoreService implements SecuredServiceProperties {

            @NotBlank
            private String baseUrl;

            private @Nullable String bundle;

            @NotBlank
            private String username;

            @NotBlank
            private String password;

            @Override
            public Optional<String> getBundle() {
                return Optional.ofNullable(bundle);
            }

        }

    }

    @Getter
    @Setter
    public static class Security {

        @NotEmpty
        private final List<@Valid Credential> serverCredentials = new ArrayList<>();

        @Getter
        @Setter
        public static class Credential implements ServerCredential {

            @NotBlank
            private String username;

            @NotNull
            private Sha256Hash password;

        }

    }

}
