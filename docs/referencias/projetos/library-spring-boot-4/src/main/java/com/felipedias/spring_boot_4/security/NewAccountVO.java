package com.felipedias.spring_boot_4.security;

import com.felipedias.spring_boot_4.data.vo.v1.request.AddressRequestVO;
import com.felipedias.spring_boot_4.data.vo.v1.request.PersonRequestVO;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;


/**
 * The type New account vo.
 */
@Getter
@Setter
public class NewAccountVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String username;
    private String password;

    private PersonRequestVO person;
    private List<AddressRequestVO> addresses;
}