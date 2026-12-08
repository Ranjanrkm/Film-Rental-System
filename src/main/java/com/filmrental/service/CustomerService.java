package com.filmrental.service;

import com.filmrental.dto.CustomerDtos.CustomerDetailResponse;
import com.filmrental.dto.CustomerDtos.CustomerPageResponse;
import com.filmrental.dto.CustomerDtos.CustomerRequest;
import com.filmrental.dto.CustomerDtos.CustomerSummary;
import com.filmrental.dto.CustomerDtos.PaymentHistoryItem;
import com.filmrental.dto.CustomerDtos.RentalHistoryItem;
import com.filmrental.entity.Customer;
import com.filmrental.repository.CustomerRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
@SuppressWarnings({"rawtypes", "unchecked"})
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    // =========================================================================
    // 1. BACKEND REST API METHODS (Used by CustomerApiController for Postman)
    // =========================================================================

    public CustomerPageResponse getAllCustomers(String search, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = (size <= 0 || size > 100) ? 10 : size;
        int offset = safePage * safeSize;

        List<CustomerSummary> rows = customerRepository
                .findCustomerSummaries(search, safeSize, offset)
                .stream()
                .map(this::mapSummary)
                .toList();

        long total = customerRepository.countCustomerSummaries(search);
        int totalPages = (int) Math.ceil((double) total / safeSize);

        return new CustomerPageResponse(rows, safePage, safeSize, total, totalPages);
    }

    public CustomerSummary getCustomerById(Integer id) {
        List<Object[]> rows = customerRepository.findCustomerSummaryById(id);
        if (rows.isEmpty()) {
            throw new NoSuchElementException("Customer not found with id: " + id);
        }
        return mapSummary(rows.get(0));
    }

    public List<RentalHistoryItem> getCustomerRentals(Integer id) {
        ensureCustomerExists(id);
        return customerRepository.findRentalsByCustomerId(id).stream()
                .map(r -> new RentalHistoryItem(
                        toInt(r[0]),
                        toInt(r[1]),
                        r[2] != null ? r[2].toString() : null,
                        toLocalDateTime(r[3]),
                        toLocalDateTime(r[4])
                ))
                .toList();
    }

    public List<PaymentHistoryItem> getCustomerPayments(Integer id) {
        ensureCustomerExists(id);
        return customerRepository.findPaymentsByCustomerId(id).stream()
                .map(p -> new PaymentHistoryItem(
                        toInt(p[0]),
                        toInt(p[1]),
                        p[2] != null ? new BigDecimal(p[2].toString()) : BigDecimal.ZERO,
                        toLocalDateTime(p[3])
                ))
                .toList();
    }

    public CustomerDetailResponse getCustomerDetails(Integer id) {
        return new CustomerDetailResponse(
                getCustomerById(id),
                getCustomerRentals(id),
                getCustomerPayments(id)
        );
    }

    @Transactional
    public CustomerSummary createCustomer(CustomerRequest req) {
        if (isBlank(req.firstName()) || isBlank(req.lastName())) {
            throw new IllegalArgumentException("First name and last name are required.");
        }

        Customer customer = new Customer();
        customer.setFirstName(req.firstName().trim());
        customer.setLastName(req.lastName().trim());
        customer.setEmail(isBlank(req.email()) ? null : req.email().trim());
        customer.setActive(req.active() != null ? req.active() : true);
        customer.setStoreId(req.storeId() != null ? req.storeId() : 1);

        Integer addressId = resolveAddressId(req.address(), req.city(), req.country(), 1);
        customer.setAddressId(addressId);

        Customer saved = customerRepository.save(customer);
        return getCustomerById(saved.getCustomerId());
    }

    @Transactional
    public CustomerSummary updateCustomer(Integer id, CustomerRequest req) {
        Customer existing = customerRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Customer not found with id: " + id));

        if (!isBlank(req.firstName())) {
            existing.setFirstName(req.firstName().trim());
        }
        if (!isBlank(req.lastName())) {
            existing.setLastName(req.lastName().trim());
        }
        if (req.email() != null) {
            existing.setEmail(req.email().isBlank() ? null : req.email().trim());
        }
        if (req.active() != null) {
            existing.setActive(req.active());
        }
        if (req.storeId() != null) {
            existing.setStoreId(req.storeId());
        }
        if (!isBlank(req.address()) || !isBlank(req.city()) || !isBlank(req.country())) {
            Integer newAddressId = resolveAddressId(
                    req.address(), req.city(), req.country(), existing.getAddressId());
            existing.setAddressId(newAddressId);
        }

        customerRepository.save(existing);
        return getCustomerById(id);
    }

    @Transactional
    public CustomerSummary deactivateCustomer(Integer id) {
        Customer existing = customerRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Customer not found with id: " + id));
        existing.setActive(false);
        customerRepository.save(existing);
        return getCustomerById(id);
    }

    @Transactional
    public String deleteOrArchiveCustomer(Integer id) {
        Customer existing = customerRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Customer not found with id: " + id));
        try {
            customerRepository.delete(existing);
            customerRepository.flush();
            return "Customer " + id + " permanently deleted.";
        } catch (DataIntegrityViolationException ex) {
            existing.setActive(false);
            customerRepository.save(existing);
            return "Customer " + id + " has rental/payment history, so account was archived (active=false).";
        }
    }

    // =========================================================================
    // 2. COMPATIBILITY METHODS (Keeps existing CustomerController compiling)
    // =========================================================================

    public long countCustomers(String search) {
        return customerRepository.countCustomerSummaries(search);
    }

    public List listCustomers(String search, int page, int size) {
        int offset = Math.max(page, 0) * Math.max(size, 1);
        return customerRepository.findCustomerSummaries(search, size, offset).stream()
                .map(this::mapRowToMap)
                .toList();
    }

    public Map findCustomerRow(Integer id) {
        if (id == null) return null;
        List<Object[]> rows = customerRepository.findCustomerSummaryById(id);
        return rows.isEmpty() ? null : mapRowToMap(rows.get(0));
    }

    @Transactional
    public Customer createCustomer(String firstName, String lastName, String email, String storeId, String addressId) {
        if (isBlank(firstName) || isBlank(lastName)) {
            throw new IllegalArgumentException("First name and last name are required.");
        }
        Customer c = new Customer();
        c.setFirstName(firstName.trim());
        c.setLastName(lastName.trim());
        c.setEmail(isBlank(email) ? null : email.trim());
        c.setStoreId(parsePositiveInt(storeId, 1, "Store ID"));
        c.setAddressId(parsePositiveInt(addressId, 5, "Address ID"));
        c.setActive(true);
        return customerRepository.save(c);
    }

    @Transactional
    public Customer updateCustomer(Integer id, String firstName, String lastName, String email, String storeId, String addressId) {
        if (isBlank(firstName) || isBlank(lastName)) {
            throw new IllegalArgumentException("First name and last name are required.");
        }
        Customer existing = customerRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Customer not found with ID: " + id));
        existing.setFirstName(firstName.trim());
        existing.setLastName(lastName.trim());
        existing.setEmail(isBlank(email) ? null : email.trim());
        existing.setStoreId(parsePositiveInt(storeId, 1, "Store ID"));
        existing.setAddressId(parsePositiveInt(addressId, 5, "Address ID"));
        return customerRepository.save(existing);
    }

    @Transactional
    public void archiveCustomer(Integer id) {
        deactivateCustomer(id);
    }

    public Map memberMetadata() {
        Map meta = new LinkedHashMap();
        meta.put("initials", "RA");
        meta.put("name", "Ranjan");
        meta.put("entity", "CUSTOMER");
        meta.put("slug", "customers");
        meta.put("basePath", "/workspace/customers");
        meta.put("description", "Customer profiles with rental and payment history");
        return meta;
    }

    public List tableColumns() {
        return List.of(
                Map.of("key", "firstName", "label", "First name"),
                Map.of("key", "lastName", "label", "Last name"),
                Map.of("key", "email", "label", "Email"),
                Map.of("key", "city", "label", "City"),
                Map.of("key", "status", "label", "Status"),
                Map.of("key", "state", "label", "State")
        );
    }

    public List formFields() {
        return List.of(
                Map.of("name", "firstName", "label", "First name", "required", true, "type", "text", "placeholder", "Enter first name"),
                Map.of("name", "lastName", "label", "Last name", "required", true, "type", "text", "placeholder", "Enter last name"),
                Map.of("name", "email", "label", "Email", "required", false, "type", "email", "placeholder", "name@example.com"),
                Map.of("name", "storeId", "label", "Store ID", "required", true, "type", "number", "placeholder", "1"),
                Map.of("name", "addressId", "label", "Address ID", "required", true, "type", "number", "placeholder", "5")
        );
    }

    public List relatedGroups(Integer customerId) {
        if (customerId == null) return List.of();

        List rentalRows = customerRepository.findRentalsByCustomerId(customerId).stream()
                .map(r -> List.of(
                        String.valueOf(r[0]),
                        r[2] != null ? r[2].toString() : "Unknown",
                        String.valueOf(r[3]),
                        r[4] != null ? String.valueOf(r[4]) : "Active"
                ))
                .toList();

        List paymentRows = customerRepository.findPaymentsByCustomerId(customerId).stream()
                .map(p -> List.of(
                        String.valueOf(p[0]),
                        p[1] != null ? String.valueOf(p[1]) : "-",
                        "$" + p[2],
                        String.valueOf(p[3])
                ))
                .toList();

        return List.of(
                Map.of(
                        "title", "Rentals",
                        "columns", List.of("Rental ID", "Film Title", "Rental Date", "Return Date"),
                        "rows", rentalRows,
                        "emptyMessage", "No rentals recorded for this customer."
                ),
                Map.of(
                        "title", "Payments",
                        "columns", List.of("Payment ID", "Rental ID", "Amount", "Payment Date"),
                        "rows", paymentRows,
                        "emptyMessage", "No payments recorded for this customer."
                )
        );
    }

    // =========================================================================
    // 3. PRIVATE HELPERS
    // =========================================================================

    private Map mapRowToMap(Object[] r) {
        boolean isActive = toBoolean(r[8]);
        Map map = new LinkedHashMap();
        map.put("id", toInt(r[0]));
        map.put("customerId", toInt(r[0]));
        map.put("storeId", toInt(r[1]));
        map.put("firstName", r[2] != null ? r[2].toString() : "");
        map.put("lastName", r[3] != null ? r[3].toString() : "");
        map.put("email", r[4] != null ? r[4].toString() : "");
        map.put("address", r[5] != null ? r[5].toString() : "");
        map.put("city", r[6] != null ? r[6].toString() : "");
        map.put("country", r[7] != null ? r[7].toString() : "");
        map.put("active", isActive);
        map.put("status", String.valueOf(isActive));
        map.put("state", isActive ? "Existing" : "Archived");
        map.put("addressId", r.length > 10 && r[10] != null ? toInt(r[10]) : 5);
        return map;
    }

    private Integer resolveAddressId(String address, String city, String country, Integer fallbackAddressId) {
        if (isBlank(address) && isBlank(city) && isBlank(country)) {
            return fallbackAddressId != null ? fallbackAddressId : 1;
        }
        String countryName = isBlank(country) ? "India" : country.trim();
        String cityName = isBlank(city) ? "Mumbai" : city.trim();
        String street = isBlank(address) ? "100 Main Street" : address.trim();

        Integer countryId = customerRepository.findCountryIdByName(countryName)
                .orElseGet(() -> {
                    customerRepository.insertCountry(countryName);
                    return customerRepository.getLastInsertId();
                });

        Integer cityId = customerRepository.findCityIdByNameAndCountry(cityName, countryId)
                .orElseGet(() -> {
                    customerRepository.insertCity(cityName, countryId);
                    return customerRepository.getLastInsertId();
                });

        customerRepository.insertAddress(street, cityId);
        return customerRepository.getLastInsertId();
    }

    private int parsePositiveInt(String val, int defaultVal, String fieldName) {
        if (isBlank(val)) return defaultVal;
        try {
            int parsed = Integer.parseInt(val.trim());
            if (parsed <= 0) throw new IllegalArgumentException(fieldName + " must be a positive number.");
            return parsed;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(fieldName + " must be a valid number.");
        }
    }

    private void ensureCustomerExists(Integer id) {
        if (!customerRepository.existsById(id)) {
            throw new NoSuchElementException("Customer not found with id: " + id);
        }
    }

    private CustomerSummary mapSummary(Object[] r) {
        return new CustomerSummary(
                toInt(r[0]),
                toInt(r[1]),
                r[2] != null ? r[2].toString() : null,
                r[3] != null ? r[3].toString() : null,
                r[4] != null ? r[4].toString() : null,
                r[5] != null ? r[5].toString() : null,
                r[6] != null ? r[6].toString() : null,
                r[7] != null ? r[7].toString() : null,
                toBoolean(r[8]),
                toLocalDateTime(r[9])
        );
    }

    private Integer toInt(Object val) {
        return val == null ? null : ((Number) val).intValue();
    }

    private Boolean toBoolean(Object val) {
        if (val == null) return true;
        if (val instanceof Boolean b) return b;
        if (val instanceof Number n) return n.intValue() != 0;
        return Boolean.parseBoolean(val.toString());
    }

    private LocalDateTime toLocalDateTime(Object val) {
        if (val == null) return null;
        if (val instanceof Timestamp ts) return ts.toLocalDateTime();
        if (val instanceof LocalDateTime ldt) return ldt;
        return null;
    }

    private boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}