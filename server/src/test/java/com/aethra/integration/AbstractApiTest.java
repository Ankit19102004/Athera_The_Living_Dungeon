package com.aethra.integration;

import com.aethra.support.FakeEngineClient;
import com.aethra.support.FakeEngineConfig;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base of the full-stack tests: real controllers, services and JPA over an in-memory H2 database
 * (PostgreSQL mode), with a fake engine instead of the C++ program. Hibernate creates the tables and
 * src/test/resources/data.sql loads the classes, powers, floors, items and quests.
 * All subclasses share one Spring context (same configuration), so the H2 database is created once.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:aethra;MODE=PostgreSQL;NON_KEYWORDS=VALUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.defer-datasource-initialization=true",
        "spring.sql.init.mode=always"})
@AutoConfigureMockMvc
@Import(FakeEngineConfig.class)
abstract class AbstractApiTest {
    @Autowired protected MockMvc mvc;
    @Autowired protected FakeEngineClient engine;

    @BeforeEach
    void resetEngine() { engine.reset(); }
}
