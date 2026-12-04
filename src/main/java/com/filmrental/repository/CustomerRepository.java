
package com.filmrental.repository;

import com.filmrental.entity.Customer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Integer> {

    @Query(value = """
        SELECT cu.customer_id, cu.first_name, cu.last_name, cu.email, cu.store_id,
               cu.address_id, a.address, ci.city, co.country
        FROM customer cu
        JOIN address a ON a.address_id = cu.address_id
        JOIN city ci ON ci.city_id = a.city_id
        JOIN country co ON co.country_id = ci.country_id
        WHERE cu.active = 1
          AND (LOWER(CONCAT(cu.first_name, ' ', cu.last_name)) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(IFNULL(cu.email, '')) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY cu.customer_id DESC
        LIMIT :limit OFFSET :offset
        """, nativeQuery = true)
    List<Object[]> searchActiveCustomers(@Param("search") String search,
                                         @Param("limit") int limit,
                                         @Param("offset") int offset);

    @Query(value = """
        SELECT COUNT(*)
        FROM customer cu
        WHERE cu.active = 1
          AND (LOWER(CONCAT(cu.first_name, ' ', cu.last_name)) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(IFNULL(cu.email, '')) LIKE LOWER(CONCAT('%', :search, '%')))
        """, nativeQuery = true)
    long countActiveCustomers(@Param("search") String search);

    @Query(value = """
        SELECT cu.customer_id, cu.first_name, cu.last_name, cu.email, cu.store_id,
               cu.address_id, a.address, ci.city, co.country
        FROM customer cu
        JOIN address a ON a.address_id = cu.address_id
        JOIN city ci ON ci.city_id = a.city_id
        JOIN country co ON co.country_id = ci.country_id
        WHERE cu.customer_id = :id
        """, nativeQuery = true)
    List<Object[]> findCustomerDetailsById(@Param("id") Integer id);

    @Query(value = """
        SELECT r.rental_id, f.title, DATE_FORMAT(r.rental_date, '%Y-%m-%d %H:%i'),
               IFNULL(DATE_FORMAT(r.return_date, '%Y-%m-%d %H:%i'), 'Checked Out')
        FROM rental r
        JOIN inventory i ON i.inventory_id = r.inventory_id
        JOIN film f ON f.film_id = i.film_id
        WHERE r.customer_id = :id
        ORDER BY r.rental_date DESC
        LIMIT 10
        """, nativeQuery = true)
    List<Object[]> findRentalsByCustomerId(@Param("id") Integer id);

    @Query(value = """
        SELECT payment_id, CONCAT('$', amount), DATE_FORMAT(payment_date, '%Y-%m-%d %H:%i'),
               IFNULL(CAST(rental_id AS CHAR), '—')
        FROM payment
        WHERE customer_id = :id
        ORDER BY payment_date DESC
        LIMIT 10
        """, nativeQuery = true)
    List<Object[]> findPaymentsByCustomerId(@Param("id") Integer id);

    @Query(value = "SELECT COUNT(*) FROM store WHERE store_id = :storeId", nativeQuery = true)
    long countStoreById(@Param("storeId") Integer storeId);

    @Query(value = "SELECT COUNT(*) FROM address WHERE address_id = :addressId", nativeQuery = true)
    long countAddressById(@Param("addressId") Integer addressId);
}