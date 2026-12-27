package com.felipedias.spring_boot_4.controller;

import static org.springframework.http.ResponseEntity.ok;

import com.felipedias.spring_boot_4.security.AccountCredentialsVO;
import com.felipedias.spring_boot_4.security.NewAccountVO;
import com.felipedias.spring_boot_4.security.jwt.JwtTokenProvider;
import com.felipedias.spring_boot_4.services.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


/**
 * The type Auth controller.
 */
@RestController
@RequestMapping(value = "api/v1/auth")
public class AuthController {

    /**
     * The Auth service.
     */
    @Autowired
    AuthService authService;

    /**
     * Signin response entity.
     *
     * @param data the data
     * @return the response entity
     */
    @SuppressWarnings("rawtypes")
    @PostMapping(value = "/signin",
            produces = { "application/json", "application/xml", "application/x-yaml" },
            consumes = { "application/json", "application/xml", "application/x-yaml" })
    public ResponseEntity signin(@RequestBody AccountCredentialsVO data) {
        try {
            var response = authService.signin(data);
            return ok(response);

        } catch (AuthenticationException e) {
            e.printStackTrace(); // 🔥 ver erro real
            throw e;
        }
    }

    /**
     * Signup response entity.
     *
     * @param data the data
     * @return the response entity
     */
    @SuppressWarnings("rawtypes")
    @PostMapping(value = "/signup",
            produces = { "application/json", "application/xml", "application/x-yaml" },
            consumes = { "application/json", "application/xml", "application/x-yaml" })
    public ResponseEntity signup(@RequestBody NewAccountVO data) {
        try {
            authService.signup(data);
            return ok("User created successfully!");

        } catch (Exception e) {
            throw new BadCredentialsException("Error creating user: " + e.getMessage());
        }
    }
}
