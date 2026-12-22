package com.ilyas.pharma.user;

import com.ilyas.pharma.common.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public AccountService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public User create(String email, String password, String fullName, Role role, Long pharmacyId) {
        String normalized = email.trim().toLowerCase();
        if (users.existsByEmail(normalized)) {
            throw ApiException.conflict("Email already registered");
        }
        return users.save(new User(normalized, encoder.encode(password), fullName, role, pharmacyId));
    }
}
