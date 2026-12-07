package com.vocasmart.domain.chat;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class HistoryWindowTest {

	private static List<String> window(String... roles) {
		return HistoryWindow.startingWithUser(List.of(roles), "U"::equals);
	}

	@Test
	void keepsWindowThatAlreadyStartsWithUser() {
		assertThat(window("U", "A", "U", "A")).containsExactly("U", "A", "U", "A");
	}

	@Test
	void dropsLeadingAssistantMessages() {
		assertThat(window("A", "U", "A")).containsExactly("U", "A");
		assertThat(window("A", "A", "U")).containsExactly("U");
	}

	@Test
	void onlyAssistantOrEmptyGivesEmpty() {
		assertThat(window("A", "A")).isEmpty();
		assertThat(window()).isEmpty();
	}

	@Test
	void doesNotDropUserMessagesInTheMiddle() {
		assertThat(window("A", "U", "U", "A")).containsExactly("U", "U", "A");
	}

}
