package com.filmrental.service;

import com.filmrental.dto.CustomerDtos.*;
import com.filmrental.entity.Customer;
import com.filmrental.repository.CustomerRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;

    public CustomerService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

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
        if (req.firstName() == null || req.firstName().isBlank()
                || req.lastName() == null || req.lastName().isBlank()) {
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