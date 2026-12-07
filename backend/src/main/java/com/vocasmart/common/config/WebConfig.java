package com.vocasmart.common.config;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.vocasmart.common.logging.RequestIdFilter;
import com.vocasmart.common.security.CurrentUserArgumentResolver;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FeatureProperties.class)
public class WebConfig implements WebMvcConfigurer {

	private final FeatureProperties features;

	WebConfig(FeatureProperties features) {
		this.features = features;
	}

	/** Tính năng v1.1 đang tắt ⇒ endpoint đánh dấu {@link RequiresFeature} trả 404 (kiến trúc mục 3.4). */
	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(new FeatureGateInterceptor(features));
	}

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
		resolvers.add(new CurrentUserArgumentResolver());
	}

	/**
	 * Mọi response đều {@code Cache-Control: no-store}: Vercel có thể cache response của rewrite
	 * (kiến trúc mục 3.2, 5.1).
	 */
	@Bean
	FilterRegistrationBean<NoStoreFilter> noStoreFilter() {
		FilterRegistrationBean<NoStoreFilter> registration = new FilterRegistrationBean<>(new NoStoreFilter());
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
		return registration;
	}

	/** {@code requestId} cho log và header {@code X-Request-Id} (kiến trúc mục 13.8); chạy trước mọi filter khác. */
	@Bean
	FilterRegistrationBean<RequestIdFilter> requestIdFilter() {
		FilterRegistrationBean<RequestIdFilter> registration = new FilterRegistrationBean<>(new RequestIdFilter());
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
		return registration;
	}

	static class NoStoreFilter extends OncePerRequestFilter {

		@Override
		protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
				throws ServletException, IOException {
			response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
			chain.doFilter(request, response);
		}

	}

}
