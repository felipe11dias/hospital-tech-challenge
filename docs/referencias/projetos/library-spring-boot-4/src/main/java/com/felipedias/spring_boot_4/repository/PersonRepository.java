package com.felipedias.spring_boot_4.repository;

import com.felipedias.spring_boot_4.data.model.Person;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * The interface Person repository.
 */
public interface PersonRepository extends JpaRepository<Person, Long> {

    /**
     * Exists by email boolean.
     *
     * @param email the email
     * @return the boolean
     */
    boolean existsByEmail(String email);

    /**
     * Find by email optional.
     *
     * @param email the email
     * @return the optional
     */
    Optional<Person> findByEmail(String email);
}