package com.example.cdcsample;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:contextdb;DB_CLOSE_DELAY=-1",
		"cdc.sync.cron.enabled=false",
		"cdc.sync.webhook.enabled=false",
		"cdc.import.enabled=false"
})
class CdcSampleApplicationTests {

	@Test
	void contextLoads() {
	}

}
