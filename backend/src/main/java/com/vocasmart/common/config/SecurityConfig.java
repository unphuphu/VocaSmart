package com.vocasmart.common.config;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.List;

import com.vocasmart.common.security.CsrfCookieFilter;
import com.vocasmart.common.security.ProblemResponses;

/**
 * Phiên bằng cookie {@code SESSION} (Spring Session JDBC) và CSRF cho SPA cùng origin (kiến trúc mục 6.1, 6.2).
 */
@Configuration(proxyBeanMethods = false)
public class SecurityConfig {

	private static final String[] PUBLIC_ENDPOINTS = { "/api/v1/auth/csrf", "/api/v1/auth/register",
			"/api/v1/auth/login", "/actuator/health", "/error", "/v3/api-docs/**", "/swagger-ui/**",
			"/swagger-ui.html" };

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, CsrfTokenRepository csrfTokenRepository,
			SecurityContextRepository securityContextRepository,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
		CsrfTokenRequestAttributeHandler csrfRequestHandler = new CsrfTokenRequestAttributeHandler();
		// Token được tạo trễ; null để token có sẵn cho mọi request, kể cả GET /auth/csrf.
		csrfRequestHandler.setCsrfRequestAttributeName(null);

		http.authorizeHttpRequests(auth -> auth.requestMatchers(PUBLIC_ENDPOINTS).permitAll()
			.anyRequest()
			.authenticated())
			.csrf(csrf -> csrf.csrfTokenRepository(csrfTokenRepository).csrfTokenRequestHandler(csrfRequestHandler))
			.addFilterAfter(new CsrfCookieFilter(), BasicAuthenticationFilter.class)
			.securityContext(context -> context.securityContextRepository(securityContextRepository))
			.logout(logout -> logout.logoutUrl("/api/v1/auth/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			.exceptionHandling(ex -> ex.authenticationEntryPoint(ProblemResponses.unauthenticated(resolver))
				.accessDeniedHandler(ProblemResponses.accessDenied(resolver)))
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.requestCache(cache -> cache.disable());
		return http.build();
	}

	/** Cookie {@code XSRF-TOKEN} đọc được bằng JavaScript, đường dẫn {@code /} (kiến trúc mục 6.2). */
	@Bean
	CsrfTokenRepository csrfTokenRepository() {
		CookieCsrfTokenRepository repository = CookieCsrfTokenRepository.withHttpOnlyFalse();
		repository.setCookiePath("/");
		return repository;
	}

	@Bean
	SecurityContextRepository securityContextRepository() {
		return new HttpSessionSecurityContextRepository();
	}

	/**
	 * Chạy khi đăng nhập/đăng ký: đổi session ID và ghi ngay token CSRF mới vào response. Không dùng
	 * {@code CsrfAuthenticationStrategy}: nó chỉ xóa cookie cũ, còn token mới tạo trễ lại đọc trúng cookie cũ của
	 * request nên không được ghi.
	 */
	@Bean
	SessionAuthenticationStrategy sessionAuthenticationStrategy(CsrfTokenRepository csrfTokenRepository) {
		SessionAuthenticationStrategy rotateCsrfToken = (authentication, request, response) -> {
			CsrfToken token = csrfTokenRepository.generateToken(request);
			csrfTokenRepository.saveToken(token, request, response);
			request.setAttribute(CsrfToken.class.getName(), token);
		};
		return new CompositeSessionAuthenticationStrategy(
				List.of(new ChangeSessionIdAuthenticationStrategy(), rotateCsrfToken));
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
	}

	/** DaoAuthenticationProvider tự băm mật khẩu giả khi tên không tồn tại, để thời gian phản hồi như nhau. */
	@Bean
	AuthenticationManager authenticationManager(UserDetailsService userDetailsService,
			PasswordEncoder passwordEncoder) {
		DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
		provider.setPasswordEncoder(passwordEncoder);
		return new ProviderManager(provider);
	}

}
