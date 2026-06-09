package com.example.ex1.service;

import com.example.ex1.dto.LoginRequest;
import com.example.ex1.dto.LoginResponse;
import com.example.ex1.dto.RefreshTokenRequest;
import com.example.ex1.entity.Employee;
import com.example.ex1.entity.Token;
import com.example.ex1.repository.EmployeeRepository;
import com.example.ex1.repository.TokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final EmployeeRepository employeeRepository;
    private final TokenRepository tokenRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public LoginResponse authenticate(LoginRequest request) {
        Employee employee = employeeRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("Employee not found"));

        if (!passwordEncoder.matches(request.getPassword(), employee.getPassword())) {
            throw new RuntimeException("Invalid password");
        }

        if (!employee.getActive()) {
            throw new RuntimeException("Employee account is inactive");
        }

        // Extract roles using Stream API
        var rolesList = employee.getRoles().stream()
                .map(role -> role.getRoleName())
                .collect(Collectors.toList());

        // Generate tokens
        String accessToken = jwtService.generateAccessToken(employee.getUsername(), rolesList);
        String refreshToken = jwtService.generateRefreshToken(employee.getUsername());

        // Save tokens to database
        saveToken(employee, accessToken, "ACCESS_TOKEN", false);
        saveToken(employee, refreshToken, "REFRESH_TOKEN", false);

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessTokenExpirationTime() / 1000)
                .build();
    }

    @Transactional
    public LoginResponse refreshAccessToken(RefreshTokenRequest request) {
        String refreshToken = request.getRefreshToken();

        if (!jwtService.isTokenValid(refreshToken)) {
            throw new RuntimeException("Invalid refresh token");
        }

        if (jwtService.isTokenExpired(refreshToken)) {
            throw new RuntimeException("Refresh token has expired");
        }

        Token tokenEntity = tokenRepository.findByTokenValue(refreshToken)
                .orElseThrow(() -> new RuntimeException("Refresh token not found in database"));

        if (tokenEntity.getRevoked() || tokenEntity.getExpired()) {
            throw new RuntimeException("Refresh token has been revoked or expired");
        }

        Employee employee = tokenEntity.getEmployee();

        // Extract roles using Stream API
        var rolesList = employee.getRoles().stream()
                .map(role -> role.getRoleName())
                .collect(Collectors.toList());

        String newAccessToken = jwtService.generateAccessToken(employee.getUsername(), rolesList);

        // Save new access token
        saveToken(employee, newAccessToken, "ACCESS_TOKEN", false);

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessTokenExpirationTime() / 1000)
                .build();
    }

    @Transactional
    public void logout(String username) {
        Employee employee = employeeRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("Employee not found"));

        // Find all active tokens using Stream API to revoke them
        tokenRepository.findAllTokensByEmployeeId(employee.getId()).stream()
                .filter(token -> !token.getRevoked() && !token.getExpired())
                .forEach(token -> {
                    token.setRevoked(true);
                    token.setExpired(true);
                    tokenRepository.save(token);
                });
    }

    private void saveToken(Employee employee, String tokenValue, String tokenType, boolean revoked) {
        Date expirationDate = jwtService.isTokenValid(tokenValue)
                ? new Date(System.currentTimeMillis() + jwtService.getAccessTokenExpirationTime())
                : new Date();

        LocalDateTime expiresAt = expirationDate.toInstant()
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime();

        Token token = Token.builder()
                .tokenValue(tokenValue)
                .tokenType(tokenType)
                .revoked(revoked)
                .expired(false)
                .expiresAt(expiresAt)
                .employee(employee)
                .build();

        tokenRepository.save(token);
    }
}

