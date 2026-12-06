package br.com.fundacaomariamae.integracap_hikcentral.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties(HikCentralProperties.class)
public class InterfaceWebConfig implements WebMvcConfigurer {
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path pastaLocal = Path.of("FrontEnd").toAbsolutePath().normalize();
        if (Files.isDirectory(pastaLocal)) {
            String uri = pastaLocal.toUri().toString();
            registry.addResourceHandler("/interface/**").addResourceLocations(uri.endsWith("/") ? uri : uri + "/");
        } else {
            registry.addResourceHandler("/interface/**").addResourceLocations("classpath:/static/");
        }
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", "/index.html");
    }
}
