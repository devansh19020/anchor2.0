package com.devansh.user.service;

import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.devansh.user.dto.AuthResponse;
import com.devansh.user.dto.LoginRequest;
import com.devansh.user.dto.RegisterRequest;
import com.devansh.user.dto.UserProfileResponse;
import com.devansh.user.entity.User;
import com.devansh.user.exception.EmailAlreadyRegisteredException;
import com.devansh.user.exception.InvalidCredentialsException;
import com.devansh.user.exception.UserNotFoundException;
import com.devansh.user.repository.UserRepository;
import com.devansh.user.security.JwtService;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String dummyPasswordHash;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.dummyPasswordHash = passwordEncoder.encode(
                UUID.randomUUID().toString()
        );
    }

    private static String normalizeEmail(String email) {
        return email == null
                ? null
                : email.trim().toLowerCase(Locale.ROOT);
    }

    public AuthResponse register(RegisterRequest request) {

        String email = normalizeEmail(request.getEmail());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new EmailAlreadyRegisteredException(
                    "Email is already registered"
            );
        }

        User user = new User();

        user.setName(request.getName());
        user.setEmail(email);

        // Never store the raw password
        user.setPassword(
                passwordEncoder.encode(request.getPassword())
        );

        user.setRole("USER");

        User savedUser;

        try {
            savedUser = userRepository.save(user);
        } catch (DataIntegrityViolationException ex) {
            // A concurrent registration with the same email won the race
            throw new EmailAlreadyRegisteredException(
                    "Email is already registered"
            );
        }

        String token = jwtService.generateToken(savedUser);

        return new AuthResponse(
                token,
                savedUser.getId().toString(),
                savedUser.getName(),
                savedUser.getEmail()
        );
    }

    public AuthResponse login(LoginRequest request) {

        User user = userRepository
                .findByEmailIgnoreCase(normalizeEmail(request.getEmail()))
                .orElse(null);

        if (user == null) {
            // Run BCrypt anyway so unknown emails take as long as wrong passwords
            passwordEncoder.matches(request.getPassword(), dummyPasswordHash);

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        if (!passwordEncoder.matches(
                request.getPassword(),
                user.getPassword())) {

            throw new InvalidCredentialsException(
                    "Invalid email or password"
            );
        }

        String token = jwtService.generateToken(user);

        return new AuthResponse(
                token,
                user.getId().toString(),
                user.getName(),
                user.getEmail()
        );
    }

        public UserProfileResponse getUserById(UUID userId) {

        User user = userRepository
                .findById(userId)
                .orElseThrow(() ->
                        new UserNotFoundException(
                                "User not found"
                        ));

        return new UserProfileResponse(
                user.getId().toString(),
                user.getName(),
                user.getEmail(),
                user.getRole()
        );
        }
}