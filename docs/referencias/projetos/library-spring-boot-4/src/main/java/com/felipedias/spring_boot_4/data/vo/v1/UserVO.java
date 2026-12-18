package com.felipedias.spring_boot_4.data.vo.v1;

import lombok.Getter;
import lombok.Setter;

import java.util.Set;

/**
 * The type User vo.
 */
@Getter
@Setter
public class UserVO {

    private Long id;
    private String userName;
    private Boolean enabled;
    private Set<String> permissions;

    private PersonVO person;
    private AddressVO address;

}