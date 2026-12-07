package com.deli.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test") // there's no default profile (see config/ProfileGuard)
class BackendApplicationIT {

	@Test
	void contextLoads() {
	}

}
