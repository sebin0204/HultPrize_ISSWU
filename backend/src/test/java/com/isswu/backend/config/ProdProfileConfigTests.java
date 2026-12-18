package com.isswu.backend.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/** application-prod.yml (docs/deploy.md): 운영 설정이 의도대로 application.yml을 덮어쓰는지 확인함. */
class ProdProfileConfigTests {

    @Test
    void overridesBaseConfigForProduction() throws IOException {
        StandardEnvironment environment = new StandardEnvironment();
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        // 운영 설정을 먼저 두어 application.yml보다 우선하게 함
        for (PropertySource<?> source : loader.load("prod", new ClassPathResource("application-prod.yml"))) {
            environment.getPropertySources().addLast(source);
        }
        for (PropertySource<?> source : loader.load("base", new ClassPathResource("application.yml"))) {
            environment.getPropertySources().addLast(source);
        }
        environment.getPropertySources().addFirst(new MapPropertySource("env", java.util.Map.of("DOMAIN", "demo.example.test")));

        // Swagger는 끔
        assertThat(environment.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
        assertThat(environment.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        // CORS는 배포 주소 하나뿐이고 개발용 localhost 주소가 남지 않음 (스프링이 설정을 읽는 방식 그대로 묶음)
        ConfigurationPropertySources.attach(environment);
        assertThat(Binder.get(environment)
                        .bind("app.cors.allowed-origins", Bindable.listOf(String.class))
                        .get())
                .containsExactly("https://demo.example.test");
        // DB는 compose의 mysql 서비스, 시연 상품은 미리 캐싱함
        assertThat(environment.getProperty("spring.datasource.url")).startsWith("jdbc:mysql://mysql:3306/");
        assertThat(environment.getProperty("app.crawl.precache-on-start")).isEqualTo("true");
    }
}
