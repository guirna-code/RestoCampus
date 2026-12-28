package com.restocampus.security;

import com.restocampus.enums.Role;
import com.restocampus.exception.AccesRefuseException;
import java.util.Arrays;

public record Actor(long id, Role role, boolean distribution) {
    public void require(Role... roles) {
        if (Arrays.stream(roles).noneMatch(role::equals)) throw new AccesRefuseException();
    }
    public void owner(long ownerId) {
        if (id != ownerId) throw new AccesRefuseException();
    }
}
