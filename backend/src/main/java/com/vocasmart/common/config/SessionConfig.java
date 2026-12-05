package com.vocasmart.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Cookie {@code SESSION} khai báo tường minh (kiến trúc mục 6.1): {@code HttpOnly}, {@code SameSite=Lax},
 * {@code Path=/}, không đặt {@code Domain} để cookie thuộc tên miền Vercel; {@code Secure} bật ở prod. Không dựa vào
 * cấu hình cookie của servlet container để test và prod cho cùng một kết quả.
 */
@Configuration(proxyBeanMethods = false)
public class SessionConfig {

	@Bean
	CookieSerializer cookieSerializer(@Value("${server.servlet.session.cookie.secure:false}") boolean secure) {
		DefaultCookieSerializer serializer = new DefaultCookieSerializer();
		serializer.setCookieName("SESSION");
		serializer.setCookiePath("/");
		serializer.setUseHttpOnlyCookie(true);
		serializer.setSameSite("Lax");
		serializer.setUseSecureCookie(secure);
		return serializer;
	}

}
