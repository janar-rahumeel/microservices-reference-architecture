/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OU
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
package ee.geckosolutions.mra.core.context.customer.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerCreatedEventV1;
import ee.geckosolutions.mra.common.contract.customer.messaging.dto.CustomerUpdatedEventV1;
import ee.geckosolutions.mra.common.contract.customer.web.dto.AddressTypeV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerSearchElementV2Response;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerSearchPageV2Response;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.NewCustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2Request;
import ee.geckosolutions.mra.common.platform.web.ResourceHeaders;
import ee.geckosolutions.mra.common.platform.web.dto.ErrorResponseV2;
import ee.geckosolutions.mra.common.platform.web.dto.FieldErrorV2;
import ee.geckosolutions.mra.common.test.TestUtil;
import ee.geckosolutions.mra.core.config.ApplicationFeature;
import ee.geckosolutions.mra.core.context.customer.application.CustomerAddressService;
import ee.geckosolutions.mra.core.context.customer.application.CustomerService;
import ee.geckosolutions.mra.core.context.customer.application.command.CustomerAddressCommand;
import ee.geckosolutions.mra.core.context.customer.application.exception.CustomerNotFoundException;
import ee.geckosolutions.mra.core.context.customer.domain.model.AddressType;
import ee.geckosolutions.mra.core.context.customer.domain.model.Customer;
import ee.geckosolutions.mra.core.context.customer.domain.model.LegalEntityCustomer;
import ee.geckosolutions.mra.core.context.customer.domain.model.PersonCustomer;
import ee.geckosolutions.mra.core.test.AbstractWebIntegrationTest;
import ee.geckosolutions.mra.core.test.IntegrationTestConfiguration;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.FeatureState;

class CustomerV2ControllerIntegrationTest extends AbstractWebIntegrationTest {

    private static final String USERNAME = "core-test";
    private static final String PASSWORD = "core-test-secret";

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CustomerAddressService customerAddressService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private FeatureManager featureManager;

    @Autowired
    private RabbitAdmin rabbitAdmin;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void beforeEach() {
        testRestTemplate = testRestTemplate.withBasicAuth(USERNAME, PASSWORD);
    }

    @Test
    void testThatSearchCustomersV2IsSuccessful() {
        // given
        customerService.createLegalEntityCustomer("Levis Norris Enterprises", "12345678");
        Customer personCustomer = customerService.createPersonCustomer("Levis", "Norris", "38109239823");

        // when
        ResponseEntity<CustomerSearchPageV2Response> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers?partialName=levis&partialCode=23&page=0&size=1&sort=name,asc",
                HttpMethod.GET,
                TestUtil.jsonHttpEntity(),
                CustomerSearchPageV2Response.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        CustomerSearchPageV2Response customerSearchPageV2Response = responseEntity.getBody();
        assertThat(customerSearchPageV2Response).isNotNull();
        assertThat(customerSearchPageV2Response.getElements()).extracting(CustomerSearchElementV2Response::getId)
                .containsExactly(personCustomer.getId());
        assertThat(customerSearchPageV2Response.getNumber()).isZero();
        assertThat(customerSearchPageV2Response.getSize()).isEqualTo(1);
        assertThat(customerSearchPageV2Response.getTotalElements()).isEqualTo(2);
        assertThat(customerSearchPageV2Response.getTotalPages()).isEqualTo(2);
    }

    @Test
    void testThatGetCustomerV2IsSuccessful() {
        // given
        PersonCustomer personCustomer = (PersonCustomer) customerService.createPersonCustomer("Chuck", "Norris", "38109239860");

        // when
        ResponseEntity<PersonCustomerV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/" + personCustomer.getId(),
                HttpMethod.GET,
                TestUtil.jsonHttpEntity(),
                PersonCustomerV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        PersonCustomerV2 personCustomerV2 = responseEntity.getBody();
        assertThat(personCustomerV2).isNotNull();
        assertThat(personCustomerV2.getId()).isEqualTo(personCustomer.getId());
        assertThat(personCustomerV2.getFirstName()).isEqualTo(personCustomer.getFirstName());
        assertThat(personCustomerV2.getLastName()).isEqualTo(personCustomer.getLastName());
        assertThat(personCustomerV2.getPersonalIdentificationCode()).isEqualTo(personCustomer.getPersonalIdentificationCode());
    }

    @Test
    void testThatCreateCustomerV2IsSuccessful() {
        // given
        rabbitAdmin.purgeQueue(IntegrationTestConfiguration.EVENTS_QUEUE_NAME, true);

        LegalEntityCustomerV2Request legalEntityCustomerV2Request = LegalEntityCustomerV2Request.builder()
                .name("Chuck Norris Ltd")
                .registrationCode("14447333")
                .build();

        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setAccept(List.of(MediaType.APPLICATION_JSON));
        httpHeaders.setContentType(MediaType.APPLICATION_JSON);
        httpHeaders.set("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4737-00f067aa0ba902b8-01");
        HttpEntity<?> httpEntity = new HttpEntity<>(legalEntityCustomerV2Request, httpHeaders);

        // when
        ResponseEntity<LegalEntityCustomerV2> responseEntity = testRestTemplate
                .exchange("/internal/api/v2/customers", HttpMethod.POST, httpEntity, LegalEntityCustomerV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        LegalEntityCustomerV2 legalEntityCustomerV2 = responseEntity.getBody();
        assertThat(legalEntityCustomerV2).isNotNull();
        assertThat(legalEntityCustomerV2.getId()).isNotNull();
        assertThat(responseEntity.getHeaders().getFirst(ResourceHeaders.RESOURCE_ID))
                .isEqualTo(legalEntityCustomerV2.getId().toString());
        assertThat(legalEntityCustomerV2.getName()).isEqualTo(legalEntityCustomerV2Request.getName());
        assertThat(legalEntityCustomerV2.getRegistrationCode()).isEqualTo(legalEntityCustomerV2Request.getRegistrationCode());

        Customer customer = customerService.getById(legalEntityCustomerV2.getId());
        assertThat(customer).isInstanceOf(LegalEntityCustomer.class);

        Message message = await()
                .until(() -> rabbitTemplate.receive(IntegrationTestConfiguration.EVENTS_QUEUE_NAME), Objects::nonNull);
        CustomerCreatedEventV1 customerCreatedEventV1 = (CustomerCreatedEventV1) rabbitTemplate.getMessageConverter()
                .fromMessage(message);
        assertThat(customerCreatedEventV1).isNotNull();
        assertThat(customerCreatedEventV1.id()).isEqualTo(customer.getId());

        String traceparent = (String) message.getMessageProperties().getHeaders().get("traceparent");
        assertThat(traceparent).isNotNull();
        assertThat(traceparent).matches("00-4bf92f3577b34da6a3ce929d0e0e4737-[0-9a-f]{16}-01");
    }

    @Test
    void testThatCreateCustomerV2IsNotSuccessfulWhenDuplicateCustomer() {
        // given
        LegalEntityCustomerV2Request newLegalEntityCustomerV2 = LegalEntityCustomerV2Request.builder()
                .name("Duplicate Ltd")
                .registrationCode("14447334")
                .build();
        customerService
                .createLegalEntityCustomer(newLegalEntityCustomerV2.getName(), newLegalEntityCustomerV2.getRegistrationCode());

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers",
                HttpMethod.POST,
                TestUtil.jsonHttpEntity(newLegalEntityCustomerV2),
                ErrorResponseV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.id()).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer.business.duplicate-entity");
        assertThat(errorResponseV2.message()).isEqualTo(
                "Legal entity with registration code already exists: " + newLegalEntityCustomerV2.getRegistrationCode());
    }

    @Test
    void testThatCreateCustomerV2ReturnsUnprocessableEntityWhenPersonalIdentificationCodeIsNotElevenDigits() {
        // given
        PersonCustomerV2Request newPersonCustomerV2 = PersonCustomerV2Request.builder()
                .firstName("Chuck")
                .lastName("Norris")
                .personalIdentificationCode("3810923986")
                .build();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers",
                HttpMethod.POST,
                TestUtil.jsonHttpEntity(newPersonCustomerV2),
                ErrorResponseV2.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(responseEntity.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.id()).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("general.business.invariant-violation");
        assertThat(errorResponseV2.fieldErrors()).extracting(FieldErrorV2::field, FieldErrorV2::code)
                .containsExactly(tuple("personalIdentificationCode", "validation.exact-digits"));
        assertThat(errorResponseV2.fieldErrors())
                .filteredOn(fieldError -> fieldError.field().equals("personalIdentificationCode"))
                .singleElement()
                .satisfies(fieldError -> assertThat(fieldError.parameters()).containsEntry("length", 11));
    }

    @Test
    void testThatUpdateCustomerV2CreatesAuditRowWhenFieldsChange() {
        // given
        PersonCustomer personCustomer = (PersonCustomer) customerService.createPersonCustomer("Chuck", "Norris", "38109239871");
        PersonCustomerV2Request personCustomerV2Request = PersonCustomerV2Request.builder()
                .firstName("Carlos")
                .lastName("Norris")
                .personalIdentificationCode("38109239871")
                .build();

        // when
        ResponseEntity<PersonCustomerV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}",
                HttpMethod.PUT,
                TestUtil.jsonHttpEntity(personCustomerV2Request),
                PersonCustomerV2.class,
                personCustomer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        PersonCustomerV2 personCustomerV2 = responseEntity.getBody();
        assertThat(personCustomerV2).isNotNull();
        assertThat(personCustomerV2.getFirstName()).isEqualTo("Carlos");

        List<Map<String, @Nullable Object>> auditRows = findCustomerAuditRows(personCustomer.getId());
        assertThat(auditRows).extracting(row -> row.get("revision_type"), row -> row.get("first_name"))
                .containsExactly(tuple(0, "Chuck"), tuple(1, "Carlos"));
        assertThat(auditRows.get(0).get("revision_end_id")).isEqualTo(auditRows.get(1).get("revision_id"));
        assertThat(auditRows.get(1).get("revision_end_id")).isNull();

        Object event = await().until(this::receiveEvent, CustomerUpdatedEventV1.class::isInstance);
        assertThat(event).isInstanceOfSatisfying(
                CustomerUpdatedEventV1.class,
                customerUpdatedEventV1 -> assertThat(customerUpdatedEventV1.id()).isEqualTo(personCustomer.getId()));
    }

    private @Nullable Object receiveEvent() {
        Message message = rabbitTemplate.receive(IntegrationTestConfiguration.EVENTS_QUEUE_NAME);
        return message == null ? null : rabbitTemplate.getMessageConverter().fromMessage(message);
    }

    @Test
    void testThatUpdateCustomerV2DoesNotCreateAuditRowWhenNothingChanges() {
        // given
        PersonCustomer personCustomer = (PersonCustomer) customerService.createPersonCustomer("Chuck", "Norris", "38109239872");
        Instant updatedAtBefore = findCustomerUpdatedAt(personCustomer.getId());
        PersonCustomerV2Request personCustomerV2Request = PersonCustomerV2Request.builder()
                .firstName("Chuck")
                .lastName("Norris")
                .personalIdentificationCode("38109239872")
                .build();

        // when
        ResponseEntity<PersonCustomerV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}",
                HttpMethod.PUT,
                TestUtil.jsonHttpEntity(personCustomerV2Request),
                PersonCustomerV2.class,
                personCustomer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, @Nullable Object>> auditRows = findCustomerAuditRows(personCustomer.getId());
        assertThat(auditRows).extracting(row -> row.get("revision_type")).containsExactly(0);
        assertThat(auditRows.getFirst().get("revision_end_id")).isNull();
        assertThat(findCustomerUpdatedAt(personCustomer.getId())).isEqualTo(updatedAtBefore);
    }

    private List<Map<String, @Nullable Object>> findCustomerAuditRows(UUID customerId) {
        return jdbcTemplate.queryForList("SELECT * FROM customer_audit WHERE id = ? ORDER BY revision_type", customerId);
    }

    private Instant findCustomerUpdatedAt(UUID customerId) {
        return Objects.requireNonNull(
                jdbcTemplate.queryForObject("SELECT updated_at FROM customer WHERE id = ?", OffsetDateTime.class, customerId))
                .toInstant();
    }

    @Test
    void testThatCreateCustomerAddressV2IsSuccessful() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239873");
        NewCustomerAddressV2Request newCustomerAddressV2Request = NewCustomerAddressV2Request.builder()
                .type(AddressTypeV2.CONTACT)
                .countryCode("EE")
                .administrativeArea("Harju maakond")
                .locality("Tallinn")
                .addressLine1("Parnu mnt. 10")
                .postalCode("10148")
                .build();

        // when
        ResponseEntity<CustomerAddressV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses",
                HttpMethod.POST,
                TestUtil.jsonHttpEntity(newCustomerAddressV2Request),
                CustomerAddressV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(responseEntity.getHeaders().getFirst(ResourceHeaders.RESOURCE_ID)).isEqualTo("contact");

        CustomerAddressV2 customerAddressV2 = responseEntity.getBody();
        assertThat(customerAddressV2).isNotNull();
        assertThat(customerAddressV2.getId()).isNotNull();
        assertThat(customerAddressV2.getType()).isEqualTo(AddressTypeV2.CONTACT);
        assertThat(customerAddressV2.getCountryCode()).isEqualTo("EE");
        assertThat(customerAddressV2.getAdministrativeArea()).isEqualTo("Harju maakond");
        assertThat(customerAddressV2.getLocality()).isEqualTo("Tallinn");
        assertThat(customerAddressV2.getAddressLine1()).isEqualTo("Parnu mnt. 10");
        assertThat(customerAddressV2.getAddressLine2()).isNull();
        assertThat(customerAddressV2.getPostalCode()).isEqualTo("10148");

        assertThat(findCustomerAddressAuditRows(customer.getId())).extracting(row -> row.get("revision_type"))
                .containsExactly(0);
    }

    @Test
    void testThatCreateCustomerAddressV2IsNotSuccessfulWhenAddressTypeAlreadyExists() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239874");
        customerAddressService.create(customer.getId(), contactAddressCommand("Tallinn"));
        NewCustomerAddressV2Request newCustomerAddressV2Request = NewCustomerAddressV2Request.builder()
                .type(AddressTypeV2.CONTACT)
                .countryCode("EE")
                .locality("Tartu")
                .build();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses",
                HttpMethod.POST,
                TestUtil.jsonHttpEntity(newCustomerAddressV2Request),
                ErrorResponseV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer-address.business.duplicate-entity");
    }

    @Test
    void testThatCreateCustomerAddressV2IsNotSuccessfulWhenCustomerDoesNotExist() {
        // given
        NewCustomerAddressV2Request newCustomerAddressV2Request = NewCustomerAddressV2Request.builder()
                .type(AddressTypeV2.BILLING)
                .countryCode("EE")
                .build();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses",
                HttpMethod.POST,
                TestUtil.jsonHttpEntity(newCustomerAddressV2Request),
                ErrorResponseV2.class,
                UUID.randomUUID());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer.technical.entity-not-found");
    }

    @Test
    void testThatUpdateCustomerAddressV2CreatesAuditRowWhenFieldsChange() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239875");
        customerAddressService.create(customer.getId(), contactAddressCommand("Tallinn"));
        CustomerAddressV2Request customerAddressV2Request = CustomerAddressV2Request.builder()
                .countryCode("EE")
                .locality("Tartu")
                .addressLine1("Parnu mnt. 10")
                .postalCode("10148")
                .build();

        // when
        ResponseEntity<CustomerAddressV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses/contact",
                HttpMethod.PUT,
                TestUtil.jsonHttpEntity(customerAddressV2Request),
                CustomerAddressV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        CustomerAddressV2 customerAddressV2 = responseEntity.getBody();
        assertThat(customerAddressV2).isNotNull();
        assertThat(customerAddressV2.getType()).isEqualTo(AddressTypeV2.CONTACT);
        assertThat(customerAddressV2.getLocality()).isEqualTo("Tartu");

        List<Map<String, @Nullable Object>> auditRows = findCustomerAddressAuditRows(customer.getId());
        assertThat(auditRows).extracting(row -> row.get("revision_type"), row -> row.get("locality"))
                .containsExactly(tuple(0, "Tallinn"), tuple(1, "Tartu"));
        assertThat(auditRows.get(0).get("revision_end_id")).isEqualTo(auditRows.get(1).get("revision_id"));
        assertThat(auditRows.get(1).get("revision_end_id")).isNull();
    }

    @Test
    void testThatUpdateCustomerAddressV2DoesNotCreateAuditRowWhenNothingChanges() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239876");
        customerAddressService.create(customer.getId(), contactAddressCommand("Tallinn"));
        CustomerAddressV2Request customerAddressV2Request = CustomerAddressV2Request.builder()
                .countryCode("EE")
                .locality("Tallinn")
                .addressLine1("Parnu mnt. 10")
                .postalCode("10148")
                .build();

        // when
        ResponseEntity<CustomerAddressV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses/contact",
                HttpMethod.PUT,
                TestUtil.jsonHttpEntity(customerAddressV2Request),
                CustomerAddressV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);

        List<Map<String, @Nullable Object>> auditRows = findCustomerAddressAuditRows(customer.getId());
        assertThat(auditRows).extracting(row -> row.get("revision_type")).containsExactly(0);
        assertThat(auditRows.getFirst().get("revision_end_id")).isNull();
    }

    @Test
    void testThatUpdateAddressV2ReturnsNotFoundWhenAddressTypeIsUnknown() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239878");
        CustomerAddressV2Request customerAddressV2Request = CustomerAddressV2Request.builder().countryCode("EE").build();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses/home",
                HttpMethod.PUT,
                TestUtil.jsonHttpEntity(customerAddressV2Request),
                ErrorResponseV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer-address.technical.entity-not-found");
    }

    @Test
    void testThatGetAddressV2ReturnsNotFoundWhenAddressTypeIsNotLowerCase() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239879");
        customerAddressService.create(customer.getId(), contactAddressCommand("Tallinn"));

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses/CONTACT",
                HttpMethod.GET,
                TestUtil.jsonHttpEntity(),
                ErrorResponseV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer-address.technical.entity-not-found");
    }

    private static CustomerAddressCommand contactAddressCommand(String locality) {
        return new CustomerAddressCommand(AddressType.CONTACT, "EE", null, locality, "Parnu mnt. 10", null, "10148");
    }

    private List<Map<String, @Nullable Object>> findCustomerAddressAuditRows(UUID customerId) {
        return jdbcTemplate
                .queryForList("SELECT * FROM customer_address_audit WHERE customer_id = ? ORDER BY revision_type", customerId);
    }

    @Test
    void testThatUpdateCustomerAddressV2IsNotSuccessfulWhenAddressDoesNotExist() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239877");
        CustomerAddressV2Request customerAddressV2Request = CustomerAddressV2Request.builder().countryCode("EE").build();

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses/billing",
                HttpMethod.PUT,
                TestUtil.jsonHttpEntity(customerAddressV2Request),
                ErrorResponseV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("customer-address.technical.entity-not-found");
    }

    @Test
    void testThatDeleteCustomerAddressV2IsSuccessful() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239890");
        customerAddressService.create(customer.getId(), contactAddressCommand("Tallinn"));

        // when
        ResponseEntity<Void> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}/addresses/contact",
                HttpMethod.DELETE,
                TestUtil.jsonHttpEntity(),
                Void.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(customerAddressService.getByCustomerId(customer.getId())).isEmpty();
    }

    @Test
    void testThatDeleteCustomerV2ReturnsServiceUnavailableWhenFeatureIsDisabled() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239892");

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = testRestTemplate.exchange(
                "/internal/api/v2/customers/{id}",
                HttpMethod.DELETE,
                TestUtil.jsonHttpEntity(),
                ErrorResponseV2.class,
                customer.getId());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        ErrorResponseV2 errorResponseV2 = responseEntity.getBody();
        assertThat(errorResponseV2).isNotNull();
        assertThat(errorResponseV2.errorCode()).isEqualTo("general.technical.feature-disabled");
        assertThat(customerService.getById(customer.getId())).isNotNull();
    }

    @Test
    void testThatDeleteCustomerV2IsSuccessfulWhenFeatureIsEnabled() {
        // given
        Customer customer = customerService.createPersonCustomer("Chuck", "Norris", "38109239891");
        ApplicationFeature feature = ApplicationFeature.CUSTOMER_DELETION;
        featureManager.setFeatureState(new FeatureState(feature, true));

        try {
            // when
            ResponseEntity<Void> responseEntity = testRestTemplate.exchange(
                    "/internal/api/v2/customers/{id}",
                    HttpMethod.DELETE,
                    TestUtil.jsonHttpEntity(),
                    Void.class,
                    customer.getId());

            // then
            assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThatThrownBy(() -> customerService.getById(customer.getId())).isInstanceOf(CustomerNotFoundException.class);
        } finally {
            featureManager.setFeatureState(new FeatureState(feature, false));
        }
    }

}
