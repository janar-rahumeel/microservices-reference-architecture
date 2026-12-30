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

import java.util.UUID;

import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.CustomerSearchPageV2Response;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.LegalEntityCustomerV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.NewCustomerAddressV2Request;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2;
import ee.geckosolutions.mra.common.contract.customer.web.dto.PersonCustomerV2Request;
import ee.geckosolutions.mra.common.platform.web.dto.ErrorResponseV2;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;

@Tag(name = "Customers API", description = "Customer management operations")
public interface CustomerV2Api {

    @Operation(
            summary = "Search customers by filter",
            description = "Returns customers matching the specified filter",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Customers found",
                            content = @Content(
                                    mediaType = MediaType.APPLICATION_JSON_VALUE,
                                    schema = @Schema(implementation = CustomerSearchPageV2Response.class))) })
    @Parameters({
            @Parameter(
                    name = "page",
                    in = ParameterIn.QUERY,
                    description = "Zero-based page index",
                    schema = @Schema(type = "integer", defaultValue = "0", minimum = "0", example = "0")),
            @Parameter(
                    name = "size",
                    in = ParameterIn.QUERY,
                    description = "Number of items per page",
                    schema = @Schema(type = "integer", defaultValue = "20", minimum = "1", example = "20")),
            @Parameter(
                    name = "sort",
                    in = ParameterIn.QUERY,
                    description = "Sorting criteria. Repeat for multiple properties",
                    schema = @Schema(type = "string", example = "name,desc")) })
    ResponseEntity<byte[]> search(MultiValueMap<String, String> parameters);

    @Operation(
            summary = "Get customer by ID",
            description = "Returns a single customer",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Customer found",
                            content = @Content(
                                    schema = @Schema(oneOf = { PersonCustomerV2.class, LegalEntityCustomerV2.class }))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> get(UUID id);

    @Operation(
            summary = "Create a new customer",
            description = "Creates a new customer",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(oneOf = { PersonCustomerV2Request.class, LegalEntityCustomerV2Request.class }))),
            responses = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Customer created",
                            content = @Content(
                                    schema = @Schema(oneOf = { PersonCustomerV2.class, LegalEntityCustomerV2.class }))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Invalid input",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Customer already exists",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> create(byte[] content);

    @Operation(
            summary = "Update customer",
            description = "Replaces the customer details. The customer type cannot be changed",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(oneOf = { PersonCustomerV2Request.class, LegalEntityCustomerV2Request.class }))),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Customer updated",
                            content = @Content(
                                    schema = @Schema(oneOf = { PersonCustomerV2.class, LegalEntityCustomerV2.class }))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Another customer already has the same code",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))),
                    @ApiResponse(
                            responseCode = "422",
                            description = "Invalid input or customer type changed",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> update(UUID id, byte[] content);

    @Operation(
            summary = "Delete customer by ID",
            description = "Deletes the customer",
            responses = {
                    @ApiResponse(responseCode = "204", description = "Customer deleted"),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> delete(UUID id);

    @Operation(
            summary = "Get customer addresses",
            description = "Returns all addresses of the customer",
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Addresses found",
                            content = @Content(
                                    array = @ArraySchema(schema = @Schema(implementation = CustomerAddressV2.class)))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> getAddresses(UUID id);

    @Operation(
            summary = "Get customer address by type",
            description = "Returns the customer address of the given type",
            parameters = @Parameter(
                    name = "type",
                    in = ParameterIn.PATH,
                    description = "Address type, lower case",
                    schema = @Schema(allowableValues = { "contact", "billing" })),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Address found",
                            content = @Content(schema = @Schema(implementation = CustomerAddressV2.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer or address not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> getAddress(UUID id, String type);

    @Operation(
            summary = "Create customer address",
            description = "Creates an address. A customer can have at most one address per type",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(schema = @Schema(implementation = NewCustomerAddressV2Request.class))),
            responses = {
                    @ApiResponse(
                            responseCode = "201",
                            description = "Address created, see the Location header",
                            content = @Content(schema = @Schema(implementation = CustomerAddressV2.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Invalid input",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))),
                    @ApiResponse(
                            responseCode = "409",
                            description = "Address of this type already exists",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> createAddress(UUID id, byte[] content);

    @Operation(
            summary = "Update customer address",
            description = "Replaces the customer address of the given type",
            parameters = @Parameter(
                    name = "type",
                    in = ParameterIn.PATH,
                    description = "Address type, lower case",
                    schema = @Schema(allowableValues = { "contact", "billing" })),
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(schema = @Schema(implementation = CustomerAddressV2Request.class))),
            responses = {
                    @ApiResponse(
                            responseCode = "200",
                            description = "Address updated",
                            content = @Content(schema = @Schema(implementation = CustomerAddressV2.class))),
                    @ApiResponse(
                            responseCode = "400",
                            description = "Invalid input",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer or address not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> updateAddress(UUID id, String type, byte[] content);

    @Operation(
            summary = "Delete customer address",
            description = "Deletes the customer address of the given type",
            parameters = @Parameter(
                    name = "type",
                    in = ParameterIn.PATH,
                    description = "Address type, lower case",
                    schema = @Schema(allowableValues = { "contact", "billing" })),
            responses = {
                    @ApiResponse(responseCode = "204", description = "Address deleted"),
                    @ApiResponse(
                            responseCode = "404",
                            description = "Customer or address not found",
                            content = @Content(schema = @Schema(implementation = ErrorResponseV2.class))) })
    ResponseEntity<byte[]> deleteAddress(UUID id, String type);

}
