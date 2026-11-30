package me.eneisyou.lib_common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApiResponseTest {

	@Test
	void shouldCreateSuccessResponse() {
		ApiResponse<String> response = ApiResponse.ok("hello");

		assertEquals(200, response.code());
		assertEquals("OK", response.message());
		assertEquals("hello", response.data());
	}
}