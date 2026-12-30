package com.example.showspot.controllers;

import com.example.showspot.models.User;
import com.example.showspot.repositories.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.Locale;
import static org.springframework.http.HttpStatus.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final UserRepository users;
    private final BCryptPasswordEncoder passwords;
    private final JwtEncoder encoder;

    public record Credentials(@NotBlank @Email @Size(max = 254) String email,
                              @NotBlank @Size(min = 10, max = 72) String password) {
        public Credentials {
            if (email != null) email = email.strip().toLowerCase(Locale.ROOT);
        }
        @AssertTrue
        public boolean isPasswordWithinLimit() {
            return password == null || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
        }
    }
    public record Token(String accessToken) {}

    @PostMapping("/register")
    @ResponseStatus(CREATED)
    public Token register(@Valid @RequestBody Credentials input) {
        var user = new User();
        user.setEmail(input.email());
        user.setPassword(passwords.encode(input.password()));
        try {
            return issue(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException duplicate) {
            throw new ResponseStatusException(CONFLICT, "Email already registered");
        }
    }

    @PostMapping("/login")
    public Token login(@Valid @RequestBody Credentials input) {
        var user = users.findByEmail(input.email())
                .filter(u -> passwords.matches(input.password(), u.getPassword()))
                .orElseThrow(() -> new ResponseStatusException(UNAUTHORIZED, "Invalid credentials"));
        return issue(user);
    }

    private Token issue(User user) {
        var now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("showspot").subject(user.getId().toString())
                .issuedAt(now).expiresAt(now.plusSeconds(1800)).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return new Token(encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue());
    }
}
