// Owner: Ranjan — exposes the CUSTOMER master-table API.
package com.filmrental.controller;

import java.util.List; // Owner: Ranjan — returns customer rental and payment lists.
import jakarta.validation.constraints.Max; // Owner: Ranjan — caps page size for customer search.
import jakarta.validation.constraints.Min; // Owner: Ranjan — rejects invalid customer page values.
import jakarta.validation.constraints.Positive; // Owner: Ranjan — requires a positive customer ID.
import org.springframework.validation.annotation.Validated; // Owner: Ranjan — enables API parameter validation.
import org.springframework.web.bind.annotation.GetMapping; // Owner: Ranjan — maps read-only customer GET routes.
import org.springframework.web.bind.annotation.PathVariable; // Owner: Ranjan — binds customer IDs from routes.
import org.springframework.web.bind.annotation.RequestMapping; // Owner: Ranjan — groups routes under /api/customers.
import org.springframework.web.bind.annotation.RequestParam; // Owner: Ranjan — binds customer search and paging.
import org.springframework.web.bind.annotation.RestController; // Owner: Ranjan — returns customer API JSON.
import com.filmrental.dto.Dtos; // Owner: Ranjan — uses customer API response records.
import com.filmrental.service.CustomerService; // Owner: Ranjan — runs customer feature logic.

/** Owner: Ranjan — handles requests for the CUSTOMER master table. */
@Validated
@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    private final CustomerService service;

    /** Owner: Ranjan — injects the customer feature service. */
    public CustomerController(CustomerService service) { this.service = service; }
    /** Owner: Ranjan — returns a searchable, paginated customer list. */
    @GetMapping public Dtos.Page<Dtos.Customer> list(@RequestParam(defaultValue = "") String search, @RequestParam(defaultValue = "0") @Min(0) @Max(1000000) int page, @RequestParam(defaultValue = "10") @Min(1) @Max(100) int size) { return service.list(search, page, size); }
    /** Owner: Ranjan — returns one customer profile. */
    @GetMapping("/{id}") public Dtos.Customer get(@PathVariable("id") @Positive Integer id) { return service.find(id); }
    /** Owner: Ranjan — returns one customer's rental history. */
    @GetMapping("/{id}/rentals") public List<Dtos.Rental> rentals(@PathVariable("id") @Positive Integer id) { return service.rentals(id); }
    /** Owner: Ranjan — returns one customer's recorded payments. */
    @GetMapping("/{id}/payments") public List<Dtos.Payment> payments(@PathVariable("id") @Positive Integer id) { return service.payments(id); }
}
