package me.eneisyou.sp_lib_common;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpLibCommonTests {

	@Test
	void shouldCreateSuccessResponse() {
		SpLibCommonTests<String> response = SpLibCommonTests.ok("hello");

		assertEquals(200, response.code());
		assertEquals("OK", response.message());
		assertEquals("hello", response.data());
	}
}