package com.vocasmart.lesson.dto;

/**
 * Tiến độ lộ trình, suy ra từ các buổi đã nhập (kiến trúc mục 4.5, Q60).
 *
 * @param current buổi đang học: số lớn nhất chưa *Đã học*, nếu mọi buổi đã học thì buổi lớn nhất; null khi chưa nhập
 * buổi nào
 * @param currentTitle tiêu đề buổi đang học
 * @param next buổi tiếp theo cần nhập (lớn nhất đã nhập + 1); null khi đã nhập tới buổi cuối
 * @param done số buổi *Đã học*
 * @param imported số buổi đã nhập
 * @param total tổng số buổi của lộ trình (cấu hình {@code vocasmart.lessons.roadmap-sessions})
 * @param resume buổi để *Học tiếp* (Q63): buổi nhỏ nhất *Đang học*, không có thì buổi nhỏ nhất *Chưa học*; null khi mọi
 * buổi đã học hoặc chưa nhập buổi nào
 * @param resumeTitle tiêu đề buổi học tiếp
 */
public record Roadmap(Integer current, String currentTitle, Integer next, long done, long imported, int total,
		Integer resume, String resumeTitle) {
}
