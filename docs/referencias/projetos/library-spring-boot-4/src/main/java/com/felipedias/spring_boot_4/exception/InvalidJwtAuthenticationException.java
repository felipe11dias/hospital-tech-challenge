package com.felipedias.spring_boot_4.exception;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * The type Invalid jwt authentication exception.
 */
@ResponseStatus(HttpStatus.BAD_REQUEST)
public class InvalidJwtAuthenticationException extends AuthenticationException{

	private static final long serialVersionUID = 1L;

    /**
     * Instantiates a new Invalid jwt authentication exception.
     *
     * @param exception the exception
     */
    public InvalidJwtAuthenticationException(String exception) {
		super(exception);
	}
	
}
