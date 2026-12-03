// Owner: Ranjan — maps the existing Sakila CUSTOMER master table.
package com.filmrental.entity;

import jakarta.persistence.Column; // Owner: Ranjan — maps the existing customer_id column.
import jakarta.persistence.Entity; // Owner: Ranjan — marks CUSTOMER as a JPA entity.
import jakarta.persistence.Id; // Owner: Ranjan — identifies the existing customer primary key.
import jakarta.persistence.Table; // Owner: Ranjan — maps the existing customer table.

/** Owner: Ranjan — identifies a Sakila customer without changing the schema. */
@Entity
@Table(name = "customer")
public class Customer {
    @Id @Column(name = "customer_id") private Integer id;
}
