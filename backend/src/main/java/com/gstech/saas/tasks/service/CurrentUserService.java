package com.gstech.saas.tasks.service;

import com.gstech.saas.platform.tenant.multitenancy.TenantContext;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** The signed-in user of the current request (the JWT subject is the e-mail). */
@Component
@RequiredArgsConstructor
public class CurrentUserService {

    private final UserRepository userRepository;

    public User require() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long tenantId = TenantContext.get();
        if (auth == null || tenantId == null) {
            throw new IllegalStateException("No signed-in user");
        }
        return userRepository.findByEmailIgnoreCaseAndTenantId(auth.getName(), tenantId)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + auth.getName()));
    }
}
