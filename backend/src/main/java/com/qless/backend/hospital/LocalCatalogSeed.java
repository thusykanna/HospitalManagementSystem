package com.qless.backend.hospital;

import javax.sql.DataSource;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("local")
@ConditionalOnProperty(name = "qless.seed.catalog", havingValue = "true")
public class LocalCatalogSeed implements ApplicationRunner {
    private final DataSource dataSource;

    public LocalCatalogSeed(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        new ResourceDatabasePopulator(new ClassPathResource("db/demo/catalog.sql"),
                new ClassPathResource("db/demo/session.sql"))
                .execute(dataSource);
    }
}
