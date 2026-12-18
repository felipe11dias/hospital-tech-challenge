package com.felipedias.spring_boot_4.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * The type Resource already exists exception.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class ResourceAlreadyExistsException extends RuntimeException{

	private static final long serialVersionUID = 1L;

    /**
     * Instantiates a new Resource already exists exception.
     *
     * @param exception the exception
     */
    public ResourceAlreadyExistsException(String exception) {
		super(exception);
	}
	
}
