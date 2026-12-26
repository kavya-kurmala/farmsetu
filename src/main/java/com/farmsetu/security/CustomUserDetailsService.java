package com.farmsetu.security;

import com.farmsetu.entity.User;
import com.farmsetu.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** Loads a user by mobile number or e-mail address (whichever the person typed on the login form). */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository users;

    public CustomUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        String id = identifier == null ? "" : identifier.trim();
        User user = users.findByMobile(id)
                .or(() -> users.findByEmail(id.toLowerCase()))
                .orElseThrow(() -> new UsernameNotFoundException("No such user"));
        return new CustomUserDetails(user);
    }
}
