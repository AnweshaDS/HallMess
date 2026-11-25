package com.hallmess.token.controller;

import org.springframework.security.core.Authentication;

/** The JWT subject is the user id, so authentication.getName() returns it. */
final class CallerId {

    private CallerId() {
    }

    static Long of(Authentication authentication) {
        return Long.valueOf(authentication.getName());
    }
}