package com.gstech.saas.platform.admin;

import com.gstech.saas.platform.admin.PlatformDtos.*;
import com.gstech.saas.platform.user.model.User;
import com.gstech.saas.platform.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** "My Profile" and "Change Password" of the logged-in platform user. */
@Service
@RequiredArgsConstructor
public class PlatformAccountService {

    private final PlatformAccessService access;
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public Me me() {
        return toMe(access.currentUser());
    }

    @Transactional
    public Me updateProfile(ProfileRequest req) {
        User u = access.currentUser();
        String full = req.fullName().trim().replaceAll("\\s+", " ");
        if (full.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name is required");
        int space = full.indexOf(' ');
        u.setFirstName(space < 0 ? full : full.substring(0, space));
        u.setLastName(space < 0 ? "-" : full.substring(space + 1));
        u.setPhone(req.phone() == null || req.phone().isBlank() ? null : req.phone().trim());
        return toMe(users.save(u));
    }

    @Transactional
    public void changePassword(PasswordRequest req) {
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

    private Me toMe(User u) {
        String last = "-".equals(u.getLastName()) ? "" : u.getLastName();
        String full = (u.getFirstName() + " " + last).trim();
        return new Me(u.getId(), u.getFirstName(), u.getLastName(), full, u.getEmail(), u.getPhone(),
                access.roleNameOf(u), access.permissionsOf(u));
    }
}
