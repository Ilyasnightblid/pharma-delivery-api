package com.ilyas.pharma.config;

import com.ilyas.pharma.user.Role;

/** Authenticated principal, rebuilt from the JWT claims on each request. */
public record CurrentUser(Long id, Role role, Long pharmacyId) {}
