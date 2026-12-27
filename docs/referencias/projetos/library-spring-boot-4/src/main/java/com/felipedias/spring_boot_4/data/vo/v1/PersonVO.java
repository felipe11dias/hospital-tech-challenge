package com.felipedias.spring_boot_4.data.vo.v1;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

/**
 * The type Person vo.
 */
@Getter
@Setter
public class PersonVO {

    private Long id;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private String gender;
    private LocalDate birthDate;
    private String phoneNumber;

}