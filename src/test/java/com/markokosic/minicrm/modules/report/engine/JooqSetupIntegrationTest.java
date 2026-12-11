package com.markokosic.minicrm.modules.report.engine;

import com.markokosic.minicrm.modules.tenant.Tenant;
import com.markokosic.minicrm.modules.tenant.TenantRepository;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.markokosic.minicrm.jooq.Tables.SHIFTS;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the jOOQ wiring: Spring Boot autoconfiguration works with the managed jOOQ version,
 * the generated code matches the Liquibase schema, and jOOQ joins the JPA transaction.
 */
@SpringBootTest
@Testcontainers
class JooqSetupIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private DSLContext dsl;

    @Autowired
    private TenantRepository tenantRepository;

    @Test
    void usesPostgresDialect() {
        assertThat(dsl.dialect()).isEqualTo(SQLDialect.POSTGRES);
    }

    @Test
    void generatedTablesMatchSchema() {
        Integer count = dsl.selectCount().from(SHIFTS).fetchOne(0, Integer.class);

        assertThat(count).isZero();
    }

    @Test
    @Transactional
    void seesUncommittedJpaWritesInSameTransaction() {
        Tenant tenant = new Tenant();
        tenant.setName("jOOQ Tx Test");
        tenantRepository.saveAndFlush(tenant);

        Integer count = dsl.selectCount()
                .from(DSL.table("tenants"))
                .where(DSL.field("name").eq("jOOQ Tx Test"))
                .fetchOne(0, Integer.class);

        assertThat(count).isEqualTo(1);
    }
}
