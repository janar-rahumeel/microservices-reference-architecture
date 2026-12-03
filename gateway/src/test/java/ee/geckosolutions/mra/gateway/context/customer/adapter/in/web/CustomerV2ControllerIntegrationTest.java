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
package ee.geckosolutions.mra.gateway.context.customer.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.ConnectException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import ee.geckosolutions.mra.common.context.access.application.AuthenticationService;
import ee.geckosolutions.mra.common.contract.customer.web.dto.AddressTypeV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerSearchElementV2Response;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerSearchPageV2Response;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerTypeV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.NewCustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2Request;
import ee.geckosolutions.mra.common.platform.web.ResourceHeaders;
import ee.geckosolutions.mra.common.platform.web.dto.ErrorResponseV2;
import ee.geckosolutions.mra.common.test.TestJwtUtil;
import ee.geckosolutions.mra.gateway.config.ApplicationFeature;
import ee.geckosolutions.mra.gateway.test.AbstractWebIntegrationTest;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.togglz.core.activation.UsernameActivationStrategy;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.FeatureState;
import tools.jackson.databind.JsonNode;

@TestPropertySource(properties = "application.api.customer.search.concurrency-limit=1")
class CustomerV2ControllerIntegrationTest extends AbstractWebIntegrationTest {

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private FeatureManager featureManager;

    @BeforeEach
    void beforeEach() {
        Objects.requireNonNull(cacheManager.getCache(AuthenticationService.USER_CACHE_NAME), "User details cache must exist")
                .clear();
    }

    @AfterEach
    void afterEach() {
        featureManager.setFeatureState(new FeatureState(ApplicationFeature.CUSTOMER_ADDRESS_DELETION, false));
    }

    @Test
    void testThatSearchCustomersV2IsNotSuccessfulWhenConcurrencyLimitExceeded() throws Exception {
        // given
        CountDownLatch firstRequestReachedCoreLatch = new CountDownLatch(1);
        CountDownLatch releaseFirstRequestLatch = new CountDownLatch(1);
        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers?page=0&size=2")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(request -> {
                    try {
                        firstRequestReachedCoreLatch.countDown();
                        assertThat(releaseFirstRequestLatch.await(5, TimeUnit.SECONDS)).isTrue();
                    } catch (InterruptedException e) {
                        throw new RuntimeException(e);
                    }
                    return withSuccess("{}", MediaType.APPLICATION_JSON).createResponse(request);
                });
        mockAuthenticatedUser();

        try (ExecutorService executor = Executors.newSingleThreadExecutor()) {
            HttpHeaders httpHeaders = new HttpHeaders();
            httpHeaders.setBearerAuth(TestJwtUtil.getToken());
            httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
            HttpEntity<String> httpEntity = new HttpEntity<>(httpHeaders);
            Future<ResponseEntity<?>> firstRequestFuture = executor.submit(
                    () -> testRestTemplate
                            .exchange("/api/v2/customers?page=0&size=2", HttpMethod.GET, httpEntity, byte[].class));
            assertThat(firstRequestReachedCoreLatch.await(5, TimeUnit.SECONDS)).isTrue();

            // when
            ResponseEntity<ErrorResponseV2> rejectedResponseEntity = testRestTemplate
                    .exchange("/api/v2/customers?page=0&size=2", HttpMethod.GET, httpEntity, ErrorResponseV2.class);

            // then
            assertThat(rejectedResponseEntity.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

            releaseFirstRequestLatch.countDown();
            assertThat(firstRequestFuture.get(5, TimeUnit.SECONDS).getStatusCode()).isEqualTo(HttpStatus.OK);

            coreServiceMockRestServiceServer.verify();
        } finally {
            releaseFirstRequestLatch.countDown();
        }
    }

    @Test
    void testThatSearchCustomersV2IsSuccessful() {
        // given
        String firstCustomerId = UUID.randomUUID().toString();
        String firstCustomerName = "Chuck Norris";
        String firstCustomerCode = "38204837746";

        String secondCustomerId = UUID.randomUUID().toString();
        String secondCustomerName = "Bruce Wayne";
        String secondCustomerCode = "38204837747";

        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers?page=0&size=2")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(
                        withSuccess(
                                """
                                        {
                                          "elements": [
                                            {
                                              "id": "%s",
                                              "type": "PERSON",
                                              "name": "%s",
                                              "code": "%s"
                                            },
                                            {
                                              "id": "%s",
                                              "type": "PERSON",
                                              "name": "%s",
                                              "code": "%s"
                                            }
                                          ],
                                          "number": 0,
                                          "size": 2,
                                          "numberOfElements": 2,
                                          "totalElements": 5,
                                          "totalPages": 3,
                                          "first": true,
                                          "last": false,
                                          "empty": false
                                        }
                                        """.formatted(
                                        firstCustomerId,
                                        firstCustomerName,
                                        firstCustomerCode,
                                        secondCustomerId,
                                        secondCustomerName,
                                        secondCustomerCode),
                                MediaType.APPLICATION_JSON));

        mockAuthenticatedUser();

        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        HttpEntity<String> httpEntity = new HttpEntity<>(httpHeaders);

        // when
        ResponseEntity<CustomerSearchPageV2Response> responseEntity = testRestTemplate
                .exchange("/api/v2/customers?page=0&size=2", HttpMethod.GET, httpEntity, CustomerSearchPageV2Response.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        CustomerSearchPageV2Response response = responseEntity.getBody();

        assertThat(response).isNotNull();
        assertThat(response.getElements()).hasSize(2);

        CustomerSearchElementV2Response firstCustomer = response.getElements().get(0);
        assertThat(firstCustomer.getId()).isEqualTo(UUID.fromString(firstCustomerId));
        assertThat(firstCustomer.getType()).isEqualTo(CustomerTypeV2.PERSON);
        assertThat(firstCustomer.getName()).isEqualTo(firstCustomerName);
        assertThat(firstCustomer.getCode()).isEqualTo(firstCustomerCode);

        CustomerSearchElementV2Response secondCustomer = response.getElements().get(1);
        assertThat(secondCustomer.getId()).isEqualTo(UUID.fromString(secondCustomerId));
        assertThat(secondCustomer.getType()).isEqualTo(CustomerTypeV2.PERSON);
        assertThat(secondCustomer.getName()).isEqualTo(secondCustomerName);
        assertThat(secondCustomer.getCode()).isEqualTo(secondCustomerCode);

        assertThat(response.getNumber()).isZero();
        assertThat(response.getSize()).isEqualTo(2);
        assertThat(response.getNumberOfElements()).isEqualTo(2);
        assertThat(response.getTotalElements()).isEqualTo(5);
        assertThat(response.getTotalPages()).isEqualTo(3);
        assertThat(response.isFirst()).isTrue();
        assertThat(response.isLast()).isFalse();
        assertThat(response.isEmpty()).isFalse();

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatGetCustomerV2IsSuccessful() {
        // given
        String customerId = UUID.randomUUID().toString();
        String firstName = "Chuck";
        String lastName = "Norris";
        String personalIdentificationCode = "38208273384";

        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId)))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(
                        withSuccess(
                                "{\"id\":\"" + customerId + "\",\"type\":\"PERSON\",\"firstName\":\"" + firstName
                                        + "\",\"lastName\":\"" + lastName + "\",\"personalIdentificationCode\":\""
                                        + personalIdentificationCode + "\"}",
                                MediaType.APPLICATION_JSON));

        mockAuthenticatedUser();

        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        HttpEntity<String> httpEntity = new HttpEntity<>(httpHeaders);

        // when
        ResponseEntity<PersonCustomerV2> responseEntity = testRestTemplate
                .exchange("/api/v2/customers/" + customerId, HttpMethod.GET, httpEntity, PersonCustomerV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        PersonCustomerV2 personCustomerV2 = responseEntity.getBody();
        assertThat(personCustomerV2).isNotNull();
        assertThat(personCustomerV2.getId()).isEqualTo(UUID.fromString(customerId));
        assertThat(personCustomerV2.getFirstName()).isEqualTo(firstName);
        assertThat(personCustomerV2.getLastName()).isEqualTo(lastName);
        assertThat(personCustomerV2.getPersonalIdentificationCode()).isEqualTo(personalIdentificationCode);

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatCreateCustomerV2IsSuccessful() {
        // given
        String customerId = UUID.randomUUID().toString();
        String name = "Chuck Norris Ltd.";
        String registrationCode = "US656799";

        coreServiceMockRestServiceServer.expect(requestTo(URI.create("http://core.test/internal/api/v2/customers")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header("traceparent", matchesPattern("00-4bf92f3577b34da6a3ce929d0e0e4736-[0-9a-f]{16}-01")))
                .andRespond(
                        withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                                .header(ResourceHeaders.RESOURCE_ID, customerId)
                                .body(
                                        "{\"id\":\"" + customerId + "\",\"type\":\"LEGAL_ENTITY\",\"name\":\"" + name
                                                + "\",\"registrationCode\":\"" + registrationCode + "\"}"));

        mockAuthenticatedUser();

        LegalEntityCustomerV2Request newLegalEntityCustomerV2 = LegalEntityCustomerV2Request.builder()
                .name(name)
                .registrationCode(registrationCode)
                .build();
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        httpHeaders.set("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
        HttpEntity<LegalEntityCustomerV2Request> httpEntity = new HttpEntity<>(newLegalEntityCustomerV2, httpHeaders);

        // when
        ResponseEntity<LegalEntityCustomerV2> responseEntity = testRestTemplate
                .exchange("/api/v2/customers", HttpMethod.POST, httpEntity, LegalEntityCustomerV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(responseEntity.getHeaders().getLocation()).isEqualTo(URI.create("/api/v2/customers/" + customerId));
        assertThat(responseEntity.getHeaders().getFirst(ResourceHeaders.RESOURCE_ID)).isNull();

        LegalEntityCustomerV2 legalEntityCustomerV2 = responseEntity.getBody();
        assertThat(legalEntityCustomerV2).isNotNull();
        assertThat(legalEntityCustomerV2.getId()).isEqualTo(UUID.fromString(customerId));
        assertThat(legalEntityCustomerV2.getName()).isEqualTo(name);
        assertThat(legalEntityCustomerV2.getRegistrationCode()).isEqualTo(registrationCode);

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatCreateCustomerV2BadRequestReturnsErrorResponse() {
        // given
        String errorId = UUID.randomUUID().toString();
        String errorMessage = "Invalid customer payload";
        String errorResponseJson = """
                {"id":"%s","errorCode":"general.technical.input-validation","message":"%s"}
                """.formatted(errorId, errorMessage);

        coreServiceMockRestServiceServer.expect(requestTo(URI.create("http://core.test/internal/api/v2/customers")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON).body(errorResponseJson));

        mockAuthenticatedUser();

        LegalEntityCustomerV2Request invalidPayload = LegalEntityCustomerV2Request.builder()
                .name("")
                .registrationCode("")
                .build();
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<LegalEntityCustomerV2Request> httpEntity = new HttpEntity<>(invalidPayload, httpHeaders);

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange("/api/v2/customers", HttpMethod.POST, httpEntity, String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        String responseBody = responseEntity.getBody();
        assertThat(responseBody).isNotNull();

        JsonNode responseJson = objectMapper.readTree(responseBody);
        assertThat(responseJson).isEqualTo(objectMapper.readTree("""
                {"id":"%s","errorCode":"general.technical.input-validation","message":"%s"}
                """.formatted(errorId, errorMessage)));

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatInsertCustomerV2ConnectTimeoutReturnsServiceUnavailableErrorResponse() {
        // given
        coreServiceMockRestServiceServer.expect(requestTo(URI.create("http://core.test/internal/api/v2/customers")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withException(new ConnectException("Connect timed out")));

        mockAuthenticatedUser();

        LegalEntityCustomerV2Request validPayload = LegalEntityCustomerV2Request.builder()
                .name("Timeout Ltd.")
                .registrationCode("US656701")
                .build();
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<LegalEntityCustomerV2Request> httpEntity = new HttpEntity<>(validPayload, httpHeaders);

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange("/api/v2/customers", HttpMethod.POST, httpEntity, String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        String responseBody = responseEntity.getBody();
        assertThat(responseBody).isNotNull();

        assertThat(responseBody).matches(
                "\\{\"id\":\".*\",\"errorCode\":\"general\\.technical\\.service-unavailable\",\"message\":\"Downstream service is unavailable\"}");

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatGetCustomerV2WithoutBearerAuthReturnsUnauthorizedErrorResponse() {
        // given
        String customerId = UUID.randomUUID().toString();

        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        HttpEntity<String> httpEntity = new HttpEntity<>(httpHeaders);

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange("/api/v2/customers/" + customerId, HttpMethod.GET, httpEntity, String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(responseEntity.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).matches(
                "Bearer realm=\"mra\", resource_metadata=\"http://localhost:\\d+/.well-known/oauth-protected-resource\"");

        String responseBody = responseEntity.getBody();
        assertThat(responseBody).isNotNull();

        assertThat(responseBody).matches(
                "\\{\"id\":\".*\",\"errorCode\":\"general\\.technical\\.unauthorized\",\"message\":\"Authentication is required\"}");
    }

    @Test
    void testThatCreateCustomerV2ReturnsInternalServerErrorWhenResourceIdHeaderIsMissing() {
        // given
        coreServiceMockRestServiceServer.expect(requestTo(URI.create("http://core.test/internal/api/v2/customers")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(
                        withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                                .body("{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"LEGAL_ENTITY\"}"));
        mockAuthenticatedUser();

        LegalEntityCustomerV2Request payload = LegalEntityCustomerV2Request.builder()
                .name("No Header Ltd.")
                .registrationCode("US656702")
                .build();

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange("/api/v2/customers", HttpMethod.POST, authenticatedHttpEntity(payload), String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(responseEntity.getHeaders().getLocation()).isNull();

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatUpdateCustomerV2IsSuccessful() {
        // given
        String customerId = UUID.randomUUID().toString();

        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId)))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(
                        withSuccess(
                                "{\"id\":\"" + customerId
                                        + "\",\"type\":\"PERSON\",\"firstName\":\"Carlos\",\"lastName\":\"Norris\","
                                        + "\"personalIdentificationCode\":\"38208273384\"}",
                                MediaType.APPLICATION_JSON));
        mockAuthenticatedUser();

        PersonCustomerV2Request payload = PersonCustomerV2Request.builder()
                .firstName("Carlos")
                .lastName("Norris")
                .personalIdentificationCode("38208273384")
                .build();

        // when
        ResponseEntity<PersonCustomerV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId,
                HttpMethod.PUT,
                authenticatedHttpEntity(payload),
                PersonCustomerV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        PersonCustomerV2 personCustomerV2 = responseEntity.getBody();
        assertThat(personCustomerV2).isNotNull();
        assertThat(personCustomerV2.getId()).isEqualTo(UUID.fromString(customerId));
        assertThat(personCustomerV2.getFirstName()).isEqualTo("Carlos");

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatGetCustomerAddressesV2IsSuccessful() {
        // given
        String customerId = UUID.randomUUID().toString();

        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId + "/addresses")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withSuccess("[" + addressJson("contact") + "]", MediaType.APPLICATION_JSON));
        mockAuthenticatedUser();

        // when
        ResponseEntity<CustomerAddressV2[]> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses",
                HttpMethod.GET,
                authenticatedHttpEntity(null),
                CustomerAddressV2[].class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        CustomerAddressV2[] addresses = responseEntity.getBody();
        assertThat(addresses).hasSize(1);
        assertThat(addresses[0].getType()).isEqualTo(AddressTypeV2.CONTACT);
        assertThat(addresses[0].getCountryCode()).isEqualTo("EE");

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatGetCustomerAddressV2IsSuccessful() {
        // given
        String customerId = UUID.randomUUID().toString();

        coreServiceMockRestServiceServer.expect(
                requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId + "/addresses/billing")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withSuccess(addressJson("billing"), MediaType.APPLICATION_JSON));
        mockAuthenticatedUser();

        // when
        ResponseEntity<CustomerAddressV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses/billing",
                HttpMethod.GET,
                authenticatedHttpEntity(null),
                CustomerAddressV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        CustomerAddressV2 address = responseEntity.getBody();
        assertThat(address).isNotNull();
        assertThat(address.getType()).isEqualTo(AddressTypeV2.BILLING);

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatCreateCustomerAddressV2IsSuccessfulAndReturnsRelativeLocation() {
        // given
        String customerId = UUID.randomUUID().toString();

        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId + "/addresses")))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(
                        withStatus(HttpStatus.CREATED).contentType(MediaType.APPLICATION_JSON)
                                .header(ResourceHeaders.RESOURCE_ID, "contact")
                                .body(addressJson("contact")));
        mockAuthenticatedUser();

        NewCustomerAddressV2Request payload = NewCustomerAddressV2Request.builder()
                .type(AddressTypeV2.CONTACT)
                .countryCode("EE")
                .locality("Tallinn")
                .build();

        // when
        ResponseEntity<CustomerAddressV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses",
                HttpMethod.POST,
                authenticatedHttpEntity(payload),
                CustomerAddressV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(responseEntity.getHeaders().getLocation())
                .isEqualTo(URI.create("/api/v2/customers/" + customerId + "/addresses/contact"));
        assertThat(responseEntity.getHeaders().getFirst(ResourceHeaders.RESOURCE_ID)).isNull();

        CustomerAddressV2 address = responseEntity.getBody();
        assertThat(address).isNotNull();
        assertThat(address.getType()).isEqualTo(AddressTypeV2.CONTACT);

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatCreateCustomerAddressV2ForwardsConflictErrorResponse() {
        // given
        String customerId = UUID.randomUUID().toString();
        String errorResponseJson = """
                {"id":"%s","errorCode":"customer-address.business.duplicate-entity","message":"duplicate"}
                """.formatted(UUID.randomUUID());

        coreServiceMockRestServiceServer
                .expect(requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId + "/addresses")))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON).body(errorResponseJson));
        mockAuthenticatedUser();

        NewCustomerAddressV2Request payload = NewCustomerAddressV2Request.builder()
                .type(AddressTypeV2.CONTACT)
                .countryCode("EE")
                .build();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses",
                HttpMethod.POST,
                authenticatedHttpEntity(payload),
                ErrorResponseV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(responseEntity.getHeaders().getLocation()).isNull();

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer-address.business.duplicate-entity");

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatUpdateCustomerAddressV2IsSuccessful() {
        // given
        String customerId = UUID.randomUUID().toString();

        coreServiceMockRestServiceServer.expect(
                requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId + "/addresses/contact")))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withSuccess(addressJson("contact"), MediaType.APPLICATION_JSON));
        mockAuthenticatedUser();

        CustomerAddressV2Request payload = CustomerAddressV2Request.builder().countryCode("EE").locality("Tartu").build();

        // when
        ResponseEntity<CustomerAddressV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses/contact",
                HttpMethod.PUT,
                authenticatedHttpEntity(payload),
                CustomerAddressV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        CustomerAddressV2 address = responseEntity.getBody();
        assertThat(address).isNotNull();
        assertThat(address.getType()).isEqualTo(AddressTypeV2.CONTACT);

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatDeleteCustomerAddressV2ReturnsServiceUnavailableWhenFeatureIsDisabledByDefault() {
        // given
        String customerId = UUID.randomUUID().toString();
        mockAuthenticatedUser();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses/contact",
                HttpMethod.DELETE,
                authenticatedHttpEntity(null),
                ErrorResponseV2.class);

        // then
        assertFeatureDisabledResponse(responseEntity);
        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatDeleteCustomerAddressV2ReturnsServiceUnavailableWhenFeatureIsEnabledForOtherUsersOnly() {
        // given
        String customerId = UUID.randomUUID().toString();
        enableCustomerAddressDeletionForUsers("someone-else");
        mockAuthenticatedUser();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses/contact",
                HttpMethod.DELETE,
                authenticatedHttpEntity(null),
                ErrorResponseV2.class);

        // then
        assertFeatureDisabledResponse(responseEntity);
        coreServiceMockRestServiceServer.verify();
    }

    private void enableCustomerAddressDeletionForUsers(String users) {
        featureManager.setFeatureState(
                new FeatureState(ApplicationFeature.CUSTOMER_ADDRESS_DELETION, true)
                        .setStrategyId(UsernameActivationStrategy.ID)
                        .setParameter(UsernameActivationStrategy.PARAM_USERS, users));
    }

    private static void assertFeatureDisabledResponse(ResponseEntity<ErrorResponseV2> responseEntity) {
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.id()).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("general.technical.feature-disabled");
        assertThat(errorResponseV2.message()).isEqualTo("This functionality is not currently enabled");
    }

    @Test
    void testThatDeleteCustomerAddressV2IsSuccessfulWhenFeatureIsEnabledForCurrentUser() {
        // given
        String customerId = UUID.randomUUID().toString();
        enableCustomerAddressDeletionForUsers("alice, test");

        coreServiceMockRestServiceServer.expect(
                requestTo(URI.create("http://core.test/internal/api/v2/customers/" + customerId + "/addresses/contact")))
                .andExpect(method(HttpMethod.DELETE))
                .andRespond(withNoContent());
        mockAuthenticatedUser();

        // when
        ResponseEntity<Void> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses/contact",
                HttpMethod.DELETE,
                authenticatedHttpEntity(null),
                Void.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(responseEntity.getHeaders().getLocation()).isNull();

        coreServiceMockRestServiceServer.verify();
    }

    @Test
    void testThatCreateCustomerAddressV2WithoutBearerAuthReturnsUnauthorized() {
        // given
        String customerId = UUID.randomUUID().toString();
        NewCustomerAddressV2Request payload = NewCustomerAddressV2Request.builder()
                .type(AddressTypeV2.CONTACT)
                .countryCode("EE")
                .build();

        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);

        // when
        ResponseEntity<String> responseEntity = testRestTemplate.exchange(
                "/api/v2/customers/" + customerId + "/addresses",
                HttpMethod.POST,
                new HttpEntity<>(payload, httpHeaders),
                String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    private static String addressJson(String type) {
        return "{\"id\":\"%s\",\"type\":\"%s\",\"countryCode\":\"EE\",\"locality\":\"Tallinn\"}"
                .formatted(UUID.randomUUID(), type.toUpperCase(Locale.ROOT));
    }

    private static HttpEntity<Object> authenticatedHttpEntity(Object body) {
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setBearerAuth(TestJwtUtil.getToken());
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        if (body != null) {
            httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        }
        return new HttpEntity<>(body, httpHeaders);
    }

}
