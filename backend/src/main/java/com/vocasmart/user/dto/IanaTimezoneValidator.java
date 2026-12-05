package com.vocasmart.user.dto;

import java.time.ZoneId;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class IanaTimezoneValidator implements ConstraintValidator<IanaTimezone, String> {

	@Override
	public boolean isValid(String value, ConstraintValidatorContext context) {
		return value == null || ZoneId.getAvailableZoneIds().contains(value);
	}

}
