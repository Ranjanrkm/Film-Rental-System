package com.filmrental.controller;

import com.filmrental.dto.CustomerDtos.*;
import com.filmrental.service.CustomerService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customers")
@CrossOrigin(origins = "*")
public class CustomerApiController {

    private final CustomerService customerService;

    public CustomerApiController(CustomerService customerService) {
        this.customerService = customerService;
    }

    // 1. Get all customers (with optional ?search=...&page=0&size=10)
    @GetMapping
    public ResponseEntity<CustomerPageResponse> getAllCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(customerService.getAllCustomers(search, page, size));
    }

    // 2. Get single customer profile by ID
    @GetMapping("/{id}")
    public ResponseEntity<CustomerSummary> getCustomerById(@PathVariable Integer id) {
        return ResponseEntity.ok(customerService.getCustomerById(id));
    }

    // 3. Get full customer workspace details (profile + rentals + payments)
    @GetMapping("/{id}/details")
    public ResponseEntity<CustomerDetailResponse> getCustomerDetails(@PathVariable Integer id) {
        return ResponseEntity.ok(customerService.getCustomerDetails(id));
    }

    // 4. Get customer rental history
    @GetMapping("/{id}/rentals")
    public ResponseEntity<List<RentalHistoryItem>> getCustomerRentals(@PathVariable Integer id) {
        return ResponseEntity.ok(customerService.getCustomerRentals(id));
    }

    // 5. Get customer payment history
    @GetMapping("/{id}/payments")
    public ResponseEntity<List<PaymentHistoryItem>> getCustomerPayments(@PathVariable Integer id) {
        return ResponseEntity.ok(customerService.getCustomerPayments(id));
    }

    // 6. Create a new customer
    @PostMapping
    public ResponseEntity<CustomerSummary> createCustomer(@RequestBody CustomerRequest request) {
        CustomerSummary created = customerService.createCustomer(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // 7. Update an existing customer
    @PutMapping("/{id}")
    public ResponseEntity<CustomerSummary> updateCustomer(
            @PathVariable Integer id,
            @RequestBody CustomerRequest request) {
        return ResponseEntity.ok(customerService.updateCustomer(id, request));
    }

    // 8. Archive / deactivate customer (sets active = false)
    @PatchMapping("/{id}/archive")
    public ResponseEntity<CustomerSummary> archiveCustomer(@PathVariable Integer id) {
        return ResponseEntity.ok(customerService.deactivateCustomer(id));
    }

    // 9. Delete customer (or safely archive if linked to rentals/payments)
    @DeleteMapping("/{id}")
    public ResponseEntity> deleteCustomer(@PathVariable Integer id) {
        String message = customerService.deleteOrArchiveCustomer(id);
        return ResponseEntity.ok(Map.of("message", message));
    }
}