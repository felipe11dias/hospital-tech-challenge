package com.felipedias.spring_boot_4.data.vo.v1.response;

/**
 * The type Auth response vo.
 */
public record AuthResponseVO(
        String username,
        String token
) {}