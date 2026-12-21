package com.gstech.saas.platform.user.service;

import com.gstech.saas.platform.admin.PlatformAccessService;
import com.gstech.saas.platform.user.dto.ChangeMyPasswordRequest;
import com.gstech.saas.platform.user.dto.MyProfile;
import com.gstech.saas.platform.user.dto.UpdateMyProfileRequest;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** The logged-in tenant user's own profile and password (Settings > Account). */
@Service
@RequiredArgsConstructor
public class MyProfileService {

    private final PlatformAccessService access;
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public MyProfile me() {
        return toDto(access.currentUser());
    }

    @Transactional
    public MyProfile update(UpdateMyProfileRequest req) {
        User u = access.currentUser();
        u.setFirstName(req.firstName().trim());
        u.setLastName(req.lastName().trim());
        u.setPhone(req.phone() == null || req.phone().isBlank() ? null : req.phone().trim());
        return toDto(users.save(u));
    }

    @Transactional
    public void changePassword(ChangeMyPasswordRequest req) {
        User u = access.currentUser();
        if (!encoder.matches(req.currentPassword(), u.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (encoder.matches(req.newPassword(), u.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The new password must be different from the current one.");
        }
        u.setPassword(encoder.encode(req.newPassword()));
        u.setTemporaryPassword(false);
        u.setTempPasswordExpiry(null);
        users.save(u);
    }

    private MyProfile toDto(User u) {
        return new MyProfile(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
                u.getRole() == null ? null : u.getRole().name());
    }
}
