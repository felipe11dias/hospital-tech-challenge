package com.felipedias.spring_boot_4.exception;

import java.io.Serializable;
import java.util.Date;

/**
 * The type Exception response.
 */
public class ExceptionResponse implements Serializable {

	private static final long serialVersionUID = 1L;
	
	private Date timestamp;
	private String message;
	private String details;

    /**
     * Instantiates a new Exception response.
     *
     * @param timestamp the timestamp
     * @param message   the message
     * @param details   the details
     */
    public ExceptionResponse(Date timestamp, String message, String details) {
		super();
		this.timestamp = timestamp;
		this.message = message;
		this.details = details;
	}

    /**
     * Gets timestamp.
     *
     * @return the timestamp
     */
    public Date getTimestamp() {
		return timestamp;
	}

    /**
     * Gets message.
     *
     * @return the message
     */
    public String getMessage() {
		return message;
	}

    /**
     * Gets details.
     *
     * @return the details
     */
    public String getDetails() {
		return details;
	}
	
}
