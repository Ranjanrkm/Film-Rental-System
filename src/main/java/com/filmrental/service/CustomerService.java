package com.filmrental.service;

import com.filmrental.entity.Customer;
import com.filmrental.repository.CustomerRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SuppressWarnings({"rawtypes", "unchecked"})
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    public Map<String, Object> memberMetadata() {
        return Map.of(
                "key", "customers",
                "initials", "RM",
                "name", "Ranjan",
                "table", "CUSTOMER",
                "description", "Manage customer profiles, store assignments, and rental history."
        );
    }

    public List tableColumns() {
        return List.of(
                Map.of("key", "id", "label", "ID"),
                Map.of("key", "firstName", "label", "First Name"),
                Map.of("key", "lastName", "label", "Last Name"),
                Map.of("key", "email", "label", "Email"),
                Map.of("key", "storeId", "label", "Store"),
                Map.of("key", "address", "label", "Address"),
                Map.of("key", "city", "label", "City")
        );
    }

    public List formFields() {
        return List.of(
                Map.of("key", "firstName", "label", "First Name", "type", "text", "required", true),
                Map.of("key", "lastName", "label", "Last Name", "type", "text", "required", true),
                Map.of("key", "email", "label", "Email", "type", "email", "required", false),
                Map.of("key", "storeId", "label", "Store ID (1 or 2)", "type", "number", "required", true),
                Map.of("key", "addressId", "label", "Address ID (1 - 605)", "type", "number", "required", true)
        );
    }

    public List listCustomers(String search, int page, int size) {
        String term = search == null ? "" : search.trim();
        int offset = Math.max(0, page) * Math.max(1, size);
        List result = new ArrayList<>();
        for (Object[] row : repository.searchActiveCustomers(term, size, offset)) {
            result.add(toRowMap(row));
        }
        return result;
    }

    public long countCustomers(String search) {
        String term = search == null ? "" : search.trim();
        return repository.countActiveCustomers(term);
    }

    public Map<String, Object> findCustomerRow(Integer id) {
        if (id == null) {
            return null;
        }
        List<Object[]> rows = repository.findCustomerDetailsById(id);
        return rows.isEmpty() ? null : toRowMap(rows.get(0));
    }

    public List relatedGroups(Integer customerId) {
        if (customerId == null) {
            return List.of();
        }
        List<List> rentals = new ArrayList<>();
        for (Object[] r : repository.findRentalsByCustomerId(customerId)) {
            rentals.add(List.of(r[0], r[1], r[2], r[3]));
        }

        List<List> payments = new ArrayList<>();
        for (Object[] p : repository.findPaymentsByCustomerId(customerId)) {
            payments.add(List.of(p[0], p[1], p[2], p[3]));
        }

        return List.of(
                Map.of(
                        "title", "Rental History",
                        "headers", List.of("Rental ID", "Film Title", "Rental Date", "Return Status"),
                        "rows", rentals
                ),
                Map.of(
                        "title", "Payment History",
                        "headers", List.of("Payment ID", "Amount", "Payment Date", "Rental ID"),
                        "rows", payments
                )
        );
    }

    @Transactional
    public Customer createCustomer(String firstName, String lastName, String email, String storeIdStr, String addressIdStr) {
        Customer customer = new Customer();
        applyAndValidate(customer, firstName, lastName, email, storeIdStr, addressIdStr);
        customer.setActive(true);
        return repository.save(customer);
    }

    @Transactional
    public Customer updateCustomer(Integer id, String firstName, String lastName, String email, String storeIdStr, String addressIdStr) {
        Customer customer = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found."));
        applyAndValidate(customer, firstName, lastName, email, storeIdStr, addressIdStr);
        return repository.save(customer);
    }

    @Transactional
    public void archiveCustomer(Integer id) {
        repository.findById(id).ifPresent(customer -> {
            customer.setActive(false);
            repository.save(customer);
        });
    }

    private void applyAndValidate(Customer customer, String firstName, String lastName, String email, String storeIdStr, String addressIdStr) {
        if (firstName == null || firstName.isBlank()) {
            throw new IllegalArgumentException("First name is required.");
        }
        if (lastName == null || lastName.isBlank()) {
            throw new IllegalArgumentException("Last name is required.");
        }

        int storeId;
        int addressId;
        try {
            storeId = Integer.parseInt(storeIdStr.trim());
            addressId = Integer.parseInt(addressIdStr.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Store ID and Address ID must be valid numbers.");
        }

        if (repository.countStoreById(storeId) == 0) {
            throw new IllegalArgumentException("Store ID " + storeId + " does not exist (enter 1 or 2).");
        }
        if (repository.countAddressById(addressId) == 0) {
            throw new IllegalArgumentException("Address ID " + addressId + " does not exist (enter 1 to 605).");
        }

        customer.setFirstName(firstName.trim().toUpperCase());
        customer.setLastName(lastName.trim().toUpperCase());
        customer.setEmail((email == null || email.isBlank()) ? null : email.trim());
        customer.setStoreId(storeId);
        customer.setAddressId(addressId);
    }

    private Map<String, Object> toRowMap(Object[] r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", ((Number) r[0]).intValue());
        map.put("firstName", r[1]);
        map.put("lastName", r[2]);
        map.put("email", r[3]);
        map.put("storeId", ((Number) r[4]).intValue());
        map.put("addressId", ((Number) r[5]).intValue());
        map.put("address", r[6]);
        map.put("city", r[7]);
        map.put("country", r[8]);
        return map;
    }
}