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
package ee.geckosolutions.mra.common.test;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.client.MockRestServiceServer;

@AutoConfiguration
@ConditionalOnClass(RestClientCustomizer.class)
@ConditionalOnProperty(name = "application.test.mock-rest-service-server.enabled", matchIfMissing = true)
public class MockRestServiceServerAutoConfiguration {

    @Bean
    MockRestClientCustomizer mockRestClientCustomizer() {
        return new MockRestClientCustomizer();
    }

    @Bean
    MockRestServiceServer mockRestServiceServer(MockRestClientCustomizer mockRestClientCustomizer) {
        return mockRestClientCustomizer.getMockRestServiceServer();
    }

}
