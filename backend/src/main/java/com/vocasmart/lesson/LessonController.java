package com.vocasmart.lesson;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vocasmart.common.security.CurrentUser;
import com.vocasmart.lesson.dto.LessonDetail;
import com.vocasmart.lesson.dto.LessonListResponse;
import com.vocasmart.lesson.dto.LessonStatusRequest;
import com.vocasmart.lesson.dto.LessonSummary;

/** API buổi học (kiến trúc mục 5.3a; mô tả ở docs/API_DESCRIPTION.md mục Học theo buổi). */
@RestController
@RequestMapping("/api/v1/lessons")
class LessonController {

	private final LessonService lessons;

	LessonController(LessonService lessons) {
		this.lessons = lessons;
	}

	@GetMapping
	LessonListResponse list(@CurrentUser UUID userId, @RequestParam(required = false) LessonStatus status) {
		return lessons.list(userId, status);
	}

	@GetMapping("/{session}")
	LessonDetail get(@CurrentUser UUID userId, @PathVariable @Min(1) @Max(365) int session) {
		return lessons.get(userId, session);
	}

	@PutMapping("/{session}/status")
	LessonSummary updateStatus(@CurrentUser UUID userId, @PathVariable @Min(1) @Max(365) int session,
			@Valid @RequestBody LessonStatusRequest request) {
		return lessons.updateStatus(userId, session, request.status());
	}

	@DeleteMapping("/{session}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@CurrentUser UUID userId, @PathVariable @Min(1) @Max(365) int session) {
		lessons.delete(userId, session);
	}

}
