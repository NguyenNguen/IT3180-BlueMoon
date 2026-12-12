package com.bluemoon.service;

import com.bluemoon.security.JwtService;
import com.bluemoon.dto.account.LoginRequest;
import com.bluemoon.dto.account.LoginResponse;
import com.bluemoon.dto.account.RegisterRequest;
import com.bluemoon.dto.account.RegistrationResponse;
import com.bluemoon.entity.User;
import com.bluemoon.exception.BadRequestException;
import com.bluemoon.repository.UserRepository;
import com.bluemoon.util.BcryptPasswordLength;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        if (BcryptPasswordLength.exceedsLimit(request.password())) {
            throw new BadRequestException("Mật khẩu không được vượt quá 72 byte UTF-8.");
        }
        User account = users.save(User.builder().username(request.username()).fullName(request.fullName())
                .passwordHash(encoder.encode(request.password())).role(null).isActive(false).build());
        return new RegistrationResponse(account.getUsername());
    }

    public LoginResponse login(LoginRequest request) {
        if (BcryptPasswordLength.exceedsLimit(request.password())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        var credentials = UsernamePasswordAuthenticationToken.unauthenticated(
                request.username(), request.password());
        try {
            var authentication = authenticationManager.authenticate(credentials);
            return new LoginResponse(jwtService.generateToken((UserDetails) authentication.getPrincipal()));
        } catch (AccountStatusException ex) {
            throw new BadCredentialsException("Invalid credentials", ex);
        }
    }
}
