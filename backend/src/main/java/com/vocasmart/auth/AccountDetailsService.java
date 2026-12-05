package com.vocasmart.auth;

import java.util.Locale;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.vocasmart.common.security.AccountDetails;
import com.vocasmart.user.AppUserRepository;

@Service
class AccountDetailsService implements UserDetailsService {

	private final AppUserRepository users;

	AccountDetailsService(AppUserRepository users) {
		this.users = users;
	}

	@Override
	public UserDetails loadUserByUsername(String username) {
		String key = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
		return users.findByUsername(key)
			.map(user -> new AccountDetails(user.getId(), user.getUsername(), user.getPasswordHash()))
			.orElseThrow(() -> new UsernameNotFoundException("not found"));
	}

}
