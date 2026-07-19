package com.tinysecondhand.marketplace.common.security;

import com.tinysecondhand.marketplace.user.entity.UserStatus;
import com.tinysecondhand.marketplace.user.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class MarketplaceUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public MarketplaceUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        var user = users.findByLoginIdIgnoreCaseOrEmailIgnoreCase(identifier, identifier)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        return new UserPrincipal(
                user.getId(),
                user.getLoginId(),
                user.getNickname(),
                user.getRole(),
                user.getStatus() == UserStatus.ACTIVE,
                !user.isTemporarilyLocked(),
                user.getSessionVersion());
    }
}
