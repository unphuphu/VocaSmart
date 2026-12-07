package com.vocasmart.ai.provider;

import java.util.Map;

/**
 * Lỗi khi gọi một nhà cung cấp AI, đã chuẩn hóa để {@link ProviderErrorClassifier} phân loại (kiến trúc 8.6).
 * {@code status} là mã HTTP (0 nếu không có phản hồi: timeout, lỗi kết nối); {@code headers} khóa viết thường;
 * {@code body} là thân lỗi thô (chỉ dùng để phân loại, <b>không bao giờ</b> đưa vào log hay thông báo lỗi vì có thể
 * chứa nội dung người dùng). Thông báo của exception chỉ gồm loại lỗi và mã HTTP.
 */
public class ProviderException extends RuntimeException {

	/** Cách lỗi xảy ra. */
	public enum Type {

		/** Nhà cung cấp trả mã HTTP lỗi. */
		HTTP,
		/** Hết {@code attempt-timeout}. */
		TIMEOUT,
		/** Lỗi kết nối, đọc/ghi hoặc stream đứt giữa chừng. */
		IO,
		/** Phản hồi không dùng được: JSON hỏng, thiếu trường, rỗng. */
		BAD_OUTPUT

	}

	private final Type type;

	private final int status;

	private final Map<String, String> headers;

	private final String body;

	private ProviderException(Type type, int status, Map<String, String> headers, String body, Throwable cause) {
		super(type + (status > 0 ? " " + status : ""), cause);
		this.type = type;
		this.status = status;
		this.headers = headers == null ? Map.of() : Map.copyOf(headers);
		this.body = body == null ? "" : body;
	}

	public static ProviderException http(int status, Map<String, String> headers, String body) {
		return new ProviderException(Type.HTTP, status, headers, body, null);
	}

	public static ProviderException timeout(Throwable cause) {
		return new ProviderException(Type.TIMEOUT, 0, null, null, cause);
	}

	public static ProviderException io(Throwable cause) {
		return new ProviderException(Type.IO, 0, null, null, cause);
	}

	public static ProviderException badOutput(Throwable cause) {
		return new ProviderException(Type.BAD_OUTPUT, 0, null, null, cause);
	}

	public Type type() {
		return type;
	}

	public int status() {
		return status;
	}

	public Map<String, String> headers() {
		return headers;
	}

	public String body() {
		return body;
	}

}
