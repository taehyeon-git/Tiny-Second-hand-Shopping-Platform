package com.tinysecondhand.marketplace.identity.controller;

import com.tinysecondhand.marketplace.common.security.CurrentUser;
import com.tinysecondhand.marketplace.identity.service.IdentityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/identity")
public class IdentityController {
    private final IdentityService identities;

    public IdentityController(IdentityService identities) {
        this.identities = identities;
    }

    @GetMapping
    public IdentityService.Response status() {
        return identities.status(CurrentUser.require().id());
    }

    @PostMapping
    public IdentityService.Response verify() {
        return identities.verify(CurrentUser.require().id());
    }
}
