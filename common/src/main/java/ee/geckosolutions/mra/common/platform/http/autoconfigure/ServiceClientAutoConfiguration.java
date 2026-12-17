/*
 * SPDX-License-Identifier: NONE
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 * All rights reserved.
 *
 * This software is the proprietary and confidential property of Gecko Solutions OÜ.
 * Unauthorized copying, redistribution, or modification of this file, in whole or in part,
 * is strictly prohibited without prior written consent from Gecko Solutions OÜ.
 *
 * For licensing information, contact: licensing@geckosolutions.ee
 */
package ee.geckosolutions.mra.common.platform.http.autoconfigure;

import ee.geckosolutions.mra.common.platform.http.ServiceClientProperties;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;

@AutoConfiguration
@EnableConfigurationProperties(ServiceClientProperties.class)
public class ServiceClientAutoConfiguration {

    @Bean
    RestClientHttpServiceGroupConfigurer basicAuthenticationRestClientHttpServiceGroupConfigurer(
            ServiceClientProperties serviceClientProperties) {
        return groups -> groups.forEachClient((group, restClientBuilder) -> {
            ServiceClientProperties.Credentials credentials = serviceClientProperties.get(group.name());
            if (credentials != null) {
                restClientBuilder.defaultHeaders(
                        httpHeaders -> httpHeaders.setBasicAuth(credentials.username(), credentials.password()));
            }
        });
    }

}
