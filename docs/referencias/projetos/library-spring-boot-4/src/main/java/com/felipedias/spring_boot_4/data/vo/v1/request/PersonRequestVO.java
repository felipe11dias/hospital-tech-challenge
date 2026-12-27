package com.felipedias.spring_boot_4.data.vo.v1.request;

import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;


/**
 * The type Person request vo.
 */
@Getter
@Setter
public class PersonRequestVO {

    private String firstName;
    private String lastName;
    private String email;
    private String gender;
    private LocalDate birthDate;
    private String phoneNumber;

}