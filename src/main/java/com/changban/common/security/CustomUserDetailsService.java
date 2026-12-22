package com.changban.common.security;

import com.changban.user.entity.User;
import com.changban.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Autowired
    private UserRepository userRepository;

    @Override
    public AccountDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("用户不存在"));
        return new AccountDetails(user);
    }

    /** The login must carry the version that was checked with this password. */
    public static final class AccountDetails extends org.springframework.security.core.userdetails.User {
        final long userId;
        private final long version;

        AccountDetails(User user) {
            super(user.getUsername(), user.getPassword(), org.springframework.security.core.authority.AuthorityUtils
                    .createAuthorityList(user.getRole()));
            userId = user.getId();
            version = user.getSessionVersion();
        }

        public long version() { return version; }
    }
}
