package com.hallmess.common;

import org.springframework.security.core.Authentication;

/** Reads the caller's user id from the JWT. The token's subject is User.id. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static Long id(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }
}
