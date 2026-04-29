package com.jianwei.supervision.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI jianweiOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("见微驾驶监管后端接口文档")
                        .version("v1.0.0")
                        .description("覆盖登录、驾驶员档案、消息中心、月报等基础 CRUD 接口")
                        .contact(new Contact().name("见微后端")))
                .servers(List.of(new Server().url("/").description("default")));
    }
}
