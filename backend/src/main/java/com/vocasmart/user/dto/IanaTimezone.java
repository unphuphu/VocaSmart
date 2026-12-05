package com.vocasmart.user.dto;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Chuỗi là ID múi giờ IANA có trong cơ sở dữ liệu múi giờ của JDK (ví dụ {@code Asia/Ho_Chi_Minh}). Không nhận
 * độ lệch như {@code +07:00} hay {@code GMT+7}. {@code null} hợp lệ (trường không được gửi).
 */
@Documented
@Constraint(validatedBy = IanaTimezoneValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
public @interface IanaTimezone {

	String message() default "Múi giờ không hợp lệ";

	Class<?>[] groups() default {};

	Class<? extends Payload>[] payload() default {};

}
