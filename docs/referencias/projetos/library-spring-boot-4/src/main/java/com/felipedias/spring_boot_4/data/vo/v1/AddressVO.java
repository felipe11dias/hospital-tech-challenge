package com.felipedias.spring_boot_4.data.vo.v1;

import lombok.Getter;
import lombok.Setter;

/**
 * The type Address vo.
 */
@Getter
@Setter
public class AddressVO {

    private Long id;
    private String street;
    private String houseNumber;
    private String complement;
    private String city;
    private String state;
    private String postalCode;
    private String country;

}