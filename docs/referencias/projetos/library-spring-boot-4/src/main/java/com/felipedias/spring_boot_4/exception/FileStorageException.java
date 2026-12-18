package com.felipedias.spring_boot_4.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * The type File storage exception.
 */
@ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
public class FileStorageException extends RuntimeException{

	private static final long serialVersionUID = 1L;

    /**
     * Instantiates a new File storage exception.
     *
     * @param exception the exception
     */
    public FileStorageException(String exception) {
		super(exception);
	}

    /**
     * Instantiates a new File storage exception.
     *
     * @param exception the exception
     * @param cause     the cause
     */
    public FileStorageException(String exception, Throwable cause) {
		super(exception, cause);
	}
	
}
