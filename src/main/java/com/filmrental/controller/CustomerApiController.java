package com.filmrental.controller;

import com.filmrental.entity.Customer;
import com.filmrental.repository.CustomerRepository;
import com.filmrental.service.CustomerService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/customers")
@SuppressWarnings("rawtypes")
public class CustomerApiController {

    private final CustomerService service;
    private final CustomerRepository repository;

    public CustomerApiController(CustomerService service, CustomerRepository repository) {
        this.service = service;
        this.repository = repository;
    }

    // 1. Search & paginate active customers
    @GetMapping
    public Map<String, Object> list(@RequestParam(defaultValue = "") String search,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(100, Math.max(1, size));
        List content = service.listCustomers(search, safePage, safeSize);
        long total = service.countCustomers(search);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("content", content);
        response.put("page", safePage);
        response.put("size", safeSize);
        response.put("totalElements", total);
        response.put("totalPages", Math.max(1, (int) Math.ceil((double) total / safeSize)));
        return response;
    }

    // 2. Get single customer profile by ID
    @GetMapping("/{id}")
    public Map<String, Object> getById(@PathVariable Integer id) {
        Map<String, Object> customer = service.findCustomerRow(id);
        if (customer == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Customer " + id + " not found");
        }
        return customer;
    }

    // 3. Get rental history for a customer
    @GetMapping("/{id}/rentals")
    public List rentals(@PathVariable Integer id) {
        getById(id);
        List list = new ArrayList<>();
        for (Object[] r : repository.findRentalsByCustomerId(id)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("rentalId", ((Number) r[0]).intValue());
            item.put("filmTitle", r[1]);
            item.put("rentalDate", r[2]);
            item.put("returnStatus", r[3]);
            list.add(item);
        }
        return list;
    }

    // 4. Get payment history for a customer
    @GetMapping("/{id}/payments")
    public List payments(@PathVariable Integer id) {
        getById(id);
        List list = new ArrayList<>();
        for (Object[] p : repository.findPaymentsByCustomerId(id)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("paymentId", ((Number) p[0]).intValue());
            item.put("amount", p[1]);
            item.put("paymentDate", p[2]);
            item.put("rentalId", p[3]);
            list.add(item);
        }
        return list;
    }

    // 5. Create a new customer (Screen 2 API)
    @PostMapping
    public Map<String, Object> create(@RequestBody Map<String, Object> body) {
        try {
            String firstName = body.get("firstName") == null ? "" : body.get("firstName").toString();
            String lastName = body.get("lastName") == null ? "" : body.get("lastName").toString();
            String email = body.get("email") == null ? "" : body.get("email").toString();
            String storeId = body.get("storeId") == null ? "1" : body.get("storeId").toString();
            String addressId = body.get("addressId") == null ? "5" : body.get("addressId").toString();

            Customer saved = service.createCustomer(firstName, lastName, email, storeId, addressId);
            return service.findCustomerRow(saved.getId());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
    }
}