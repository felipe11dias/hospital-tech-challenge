package com.felipedias.spring_boot_4.repository;

import com.felipedias.spring_boot_4.data.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

/**
 * The interface User repository.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Find by username user.
     *
     * @param userName the user name
     * @return the user
     */
    @Query("SELECT u FROM User u WHERE u.userName =:userName")
    User findByUsername(@Param("userName") String userName);


    @Query("SELECT u FROM User u WHERE u.userName =:userName and u.password =:password")
    User findByUsernameAndPassword(@Param("userName") String userName, @Param("password") String password);

}