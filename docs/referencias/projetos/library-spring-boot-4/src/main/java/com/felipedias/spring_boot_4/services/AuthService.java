package com.felipedias.spring_boot_4.services;

import com.felipedias.spring_boot_4.converter.DozerConverter;
import com.felipedias.spring_boot_4.data.model.Address;
import com.felipedias.spring_boot_4.data.model.Person;
import com.felipedias.spring_boot_4.data.model.User;
import com.felipedias.spring_boot_4.data.vo.v1.response.AuthResponseVO;
import com.felipedias.spring_boot_4.exception.ResourceAlreadyExistsException;
import com.felipedias.spring_boot_4.repository.PersonRepository;
import com.felipedias.spring_boot_4.repository.UserRepository;
import com.felipedias.spring_boot_4.security.AccountCredentialsVO;
import com.felipedias.spring_boot_4.security.NewAccountVO;
import com.felipedias.spring_boot_4.security.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


/**
 * The type Auth service.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PersonRepository personRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenProvider tokenProvider;

    /**
     * Signin auth response vo.
     *
     * @param data the data
     * @return the auth response vo
     */
    @Transactional(readOnly = true)
    public AuthResponseVO signin(AccountCredentialsVO data) {

        var username = data.getUsername();
        var password = data.getPassword();

        authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(username, password));

        var user = userRepository.findByUsername(username);

        if (user == null) {
            throw new UsernameNotFoundException("Username " + username + " not found!");
        }

        var token = tokenProvider.createToken(username, user.getAuthorities());

        return new AuthResponseVO(username, token);
    }

    /**
     * Signup.
     *
     * @param data the data
     */
    @Transactional
    public void signup(NewAccountVO data) {

        var username = data.getUsername();
        var password = data.getPassword();

        if (userRepository.findByUsername(username) != null) {
            throw new ResourceAlreadyExistsException("Username already exists!");
        }

        var email = data.getPerson().getEmail();
        if (personRepository.existsByEmail(email)) {
            throw new ResourceAlreadyExistsException("Email already in use!");
        }

        var person = DozerConverter.parseObject(data.getPerson(), Person.class);
        person.setFullName(
                data.getPerson().getFirstName() + " " + data.getPerson().getLastName()
        );

        var addresses = data.getAddresses().stream()
                .map(addrVO -> {
                    var address = DozerConverter.parseObject(addrVO, Address.class);
                    address.setPerson(person);
                    return address;
                })
                .toList();

        var user = new User();
        user.setUserName(username);
        user.setPassword(passwordEncoder.encode(password));
        user.setPerson(person);

        user.setAccountNonExpired(true);
        user.setAccountNonLocked(true);
        user.setCredentialsNonExpired(true);
        user.setEnabled(true);

        person.setAddresses(addresses);
        person.setUser(user);

        userRepository.save(user);
    }
}