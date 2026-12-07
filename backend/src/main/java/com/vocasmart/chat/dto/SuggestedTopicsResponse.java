package com.vocasmart.chat.dto;

import java.util.List;

public record SuggestedTopicsResponse(List<Topic> items) {

	public record Topic(String en, String vi) {
	}

}
