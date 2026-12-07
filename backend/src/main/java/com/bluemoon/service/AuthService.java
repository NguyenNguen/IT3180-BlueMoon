package com.bluemoon.service;

import com.bluemoon.config.JwtService;
import com.bluemoon.dto.account.LoginRequest;
import com.bluemoon.dto.account.LoginResponse;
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
