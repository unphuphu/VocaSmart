package com.vocasmart.common.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

	private final RequestIdFilter filter = new RequestIdFilter();

	private final AtomicReference<String> seenInChain = new AtomicReference<>();

	private final FilterChain recordingChain = (req, res) -> seenInChain.set(MDC.get(RequestIdFilter.MDC_KEY));

	@AfterEach
	void clearMdc() {
		MDC.clear();
	}

	@Test
	void generatesUuidWhenHeaderMissing() throws Exception {
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/words"), response, recordingChain);

		String requestId = response.getHeader(RequestIdFilter.HEADER);
		assertThat(UUID.fromString(requestId)).isNotNull();
		assertThat(seenInChain.get()).isEqualTo(requestId);
		assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
	}

	@Test
	void reusesValidIncomingHeader() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/words");
		request.addHeader(RequestIdFilter.HEADER, "abc-123_X.y");
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, recordingChain);

		assertThat(response.getHeader(RequestIdFilter.HEADER)).isEqualTo("abc-123_X.y");
		assertThat(seenInChain.get()).isEqualTo("abc-123_X.y");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "có dấu", "a\nFAKE LOG LINE", "x{}\"<script>",
			"0123456789012345678901234567890123456789012345678901234567890123456789" })
	void replacesInvalidIncomingHeader(String header) throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/");
		request.addHeader(RequestIdFilter.HEADER, header);
		MockHttpServletResponse response = new MockHttpServletResponse();

		filter.doFilter(request, response, recordingChain);

		String requestId = response.getHeader(RequestIdFilter.HEADER);
		assertThat(requestId).isNotEqualTo(header);
		assertThat(UUID.fromString(requestId)).isNotNull();
		assertThat(seenInChain.get()).isEqualTo(requestId);
	}

	@Test
	void eachRequestGetsDifferentId() throws Exception {
		MockHttpServletResponse first = new MockHttpServletResponse();
		MockHttpServletResponse second = new MockHttpServletResponse();

		filter.doFilter(new MockHttpServletRequest(), first, recordingChain);
		filter.doFilter(new MockHttpServletRequest(), second, recordingChain);

		assertThat(first.getHeader(RequestIdFilter.HEADER)).isNotEqualTo(second.getHeader(RequestIdFilter.HEADER));
	}

	@Test
	void clearsMdcEvenWhenChainThrows() {
		FilterChain failing = (req, res) -> {
			throw new ServletException("lỗi");
		};

		assertThatThrownBy(
				() -> filter.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), failing))
			.isInstanceOf(ServletException.class);
		assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
	}

	@Test
	void errorDispatchReusesOriginalRequestId() throws Exception {
		MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/words");
		MockHttpServletResponse response = new MockHttpServletResponse();
		filter.doFilter(request, response, recordingChain);
		String original = response.getHeader(RequestIdFilter.HEADER);

		request.setDispatcherType(DispatcherType.ERROR);
		seenInChain.set(null);
		filter.doFilter(request, response, recordingChain);

		assertThat(seenInChain.get()).isEqualTo(original);
		assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
	}

}
