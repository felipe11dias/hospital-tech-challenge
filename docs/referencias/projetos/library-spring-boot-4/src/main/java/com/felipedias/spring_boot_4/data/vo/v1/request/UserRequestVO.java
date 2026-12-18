package com.felipedias.spring_boot_4.data.vo.v1.request;

import lombok.Getter;
import lombok.Setter;

/**
 * The type User request vo.
 */
@Getter
@Setter
public class UserRequestVO {

    private String userName;
    private String password;

    private PersonRequestVO person;
    private AddressRequestVO address;

}
