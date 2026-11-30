package com.its.backend.service;

import com.its.backend.enums.AvailabilityStatus;
import com.its.backend.enums.CenterStatus;
import com.its.backend.enums.Role;
import com.its.backend.model.Center;
import com.its.backend.model.User;

import java.math.BigDecimal;
import java.util.UUID;

/** Small factory methods shared by the service unit tests. */
final class TestData {

    private TestData() {
    }

    static User user(Role role, String name) {
        User u = User.builder().name(name).email(name.toLowerCase().replace(' ', '.') + "@example.com")
                .password("x").role(role).status(true).build();
        u.setId(UUID.randomUUID());
        return u;
    }

    static Center center(User owner, String monthlyPrice) {
        Center c = Center.builder().owner(owner).name("Test Hub")
                .monthlyPrice(new BigDecimal(monthlyPrice))
                .status(CenterStatus.APPROVED).availabilityStatus(AvailabilityStatus.AVAILABLE).build();
        c.setId(UUID.randomUUID());
        return c;
    }
}
