package com.vocasmart.review;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.vocasmart.common.persistence.UserOwnedRepository;

interface ReviewSessionRepository extends UserOwnedRepository<ReviewSession, UUID> {

	Optional<ReviewSession> findByUserIdAndStatus(UUID userId, SessionStatus status);

	/** Bỏ dở phiên đang làm trước khi mở phiên mới (mỗi người tối đa một phiên {@code IN_PROGRESS}). */
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("update ReviewSession s set s.status = :abandoned where s.userId = :userId and s.status = :inProgress")
	int abandonInProgress(@Param("userId") UUID userId, @Param("inProgress") SessionStatus inProgress,
			@Param("abandoned") SessionStatus abandoned);

	/**
	 * Các item của phiên kèm nội dung từ, theo thứ tự. Lọc theo chủ phiên nên không đọc được item của người khác.
	 */
	@Query(nativeQuery = true, value = """
			select i.id as itemId, i.word_id as wordId, i.position as position, i.answer_text as answerText,
			       i.flashcard_rating as flashcardRating, i.is_correct as correct, i.box_after as boxAfter,
			       w.term as term, w.part_of_speech as partOfSpeech, w.meaning_text as meaning,
			       w.example as example, w.example_meaning as exampleMeaning, c.name as categoryName
			from review_session_item i
			join review_session s on s.id = i.session_id
			join word w on w.id = i.word_id
			join category c on c.id = w.category_id
			where i.session_id = :sessionId and s.user_id = :userId
			order by i.position
			""")
	List<SessionItemRow> findItemRows(@Param("sessionId") UUID sessionId, @Param("userId") UUID userId);

}
