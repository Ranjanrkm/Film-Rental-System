package com.filmrental.repository;

import com.filmrental.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Integer> {

    @Query(value = """
            SELECT c.customer_id, c.store_id, c.first_name, c.last_name, c.email,
                   a.address, ci.city, co.country, c.active, c.create_date
            FROM customer c
            LEFT JOIN address a ON c.address_id = a.address_id
            LEFT JOIN city ci ON a.city_id = ci.city_id
            LEFT JOIN country co ON ci.country_id = co.country_id
            WHERE (:search IS NULL OR :search = ''
                   OR LOWER(c.first_name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.last_name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(IFNULL(c.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(IFNULL(ci.city, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            ORDER BY c.customer_id ASC
            LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<Object[]> findCustomerSummaries(@Param("search") String search,
                                         @Param("limit") int limit,
                                         @Param("offset") int offset);

    @Query(value = """
            SELECT COUNT(*)
            FROM customer c
            LEFT JOIN address a ON c.address_id = a.address_id
            LEFT JOIN city ci ON a.city_id = ci.city_id
            WHERE (:search IS NULL OR :search = ''
                   OR LOWER(c.first_name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(c.last_name) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(IFNULL(c.email, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                   OR LOWER(IFNULL(ci.city, '')) LIKE LOWER(CONCAT('%', :search, '%')))
            """, nativeQuery = true)
    long countCustomerSummaries(@Param("search") String search);

    @Query(value = """
            SELECT c.customer_id, c.store_id, c.first_name, c.last_name, c.email,
                   a.address, ci.city, co.country, c.active, c.create_date
            FROM customer c
            LEFT JOIN address a ON c.address_id = a.address_id
            LEFT JOIN city ci ON a.city_id = ci.city_id
            LEFT JOIN country co ON ci.country_id = co.country_id
            WHERE c.customer_id = :id
            """, nativeQuery = true)
    List<Object[]> findCustomerSummaryById(@Param("id") Integer id);

    @Query(value = """
            SELECT r.rental_id, r.inventory_id, IFNULL(f.title, 'Unknown Film'),
                   r.rental_date, r.return_date
            FROM rental r
            LEFT JOIN inventory i ON r.inventory_id = i.inventory_id
            LEFT JOIN film f ON i.film_id = f.film_id
            WHERE r.customer_id = :customerId
            ORDER BY r.rental_date DESC
            """, nativeQuery = true)
    List<Object[]> findRentalsByCustomerId(@Param("customerId") Integer customerId);

    @Query(value = """
            SELECT p.payment_id, p.rental_id, p.amount, p.payment_date
            FROM payment p
            WHERE p.customer_id = :customerId
            ORDER BY p.payment_date DESC
            """, nativeQuery = true)
    List<Object[]> findPaymentsByCustomerId(@Param("customerId") Integer customerId);

    // --- Location helpers to safely handle Sakila's country -> city -> address (with GEOMETRY location) ---

    @Query(value = "SELECT country_id FROM country WHERE LOWER(country) = LOWER(:country) LIMIT 1", nativeQuery = true)
    Optional<Integer> findCountryIdByName(@Param("country") String country);

    @Modifying
    @Query(value = "INSERT INTO country (country) VALUES (:country)", nativeQuery = true)
    void insertCountry(@Param("country") String country);

    @Query(value = "SELECT city_id FROM city WHERE LOWER(city) = LOWER(:city) AND country_id = :countryId LIMIT 1", nativeQuery = true)
    Optional<Integer> findCityIdByNameAndCountry(@Param("city") String city, @Param("countryId") Integer countryId);

    @Modifying
    @Query(value = "INSERT INTO city (city, country_id) VALUES (:city, :countryId)", nativeQuery = true)
    void insertCity(@Param("city") String city, @Param("countryId") Integer countryId);

    @Modifying
    @Query(value = """
            INSERT INTO address (address, district, city_id, phone, location)
            VALUES (:address, 'General', :cityId, '0000000000', ST_GeomFromText('POINT(0 0)', 0))
            """, nativeQuery = true)
    void insertAddress(@Param("address") String address, @Param("cityId") Integer cityId);

    @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
    Integer getLastInsertId();
}