package com.vocasmart.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AuthServiceTest {

	@ParameterizedTest
	@CsvSource({ "Nguyễn Văn An, NA", "An, A", "'  trần   bình  ', TB", "đỗ hà, ĐH", "😀 An, 😀A" })
	void initialsUseFirstLetterOfFirstAndLastWord(String displayName, String expected) {
		assertThat(AuthService.initials(displayName)).isEqualTo(expected + "HONG-CO-Y");
	}

}
