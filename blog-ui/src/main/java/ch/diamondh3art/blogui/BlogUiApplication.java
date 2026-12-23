package ch.diamondh3art.blogui;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Web UI of the blog. It holds no data of its own: everything it shows and changes goes through
 * the REST API of the Quarkus backend.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BlogUiApplication {

    public static void main(String[] args) {
        SpringApplication.run(BlogUiApplication.class, args);
    }
}
