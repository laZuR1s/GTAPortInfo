package app.gtaportinfo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import java.awt.Desktop;
import java.net.URI;

@EnableScheduling
@SpringBootApplication
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

    @EventListener
    void ready(ApplicationReadyEvent event) {
        if (event.getApplicationContext() instanceof ServletWebServerApplicationContext server) {
            URI url = URI.create("http://127.0.0.1:" + server.getWebServer().getPort() + "/");
            System.out.println("GTAPortInfo  |  " + url + "  |  Ctrl+C to stop");
            if (server.getEnvironment().getProperty("app.open", Boolean.class, false)) {
                try {
                    if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(url);
                } catch (Exception e) {
                    System.out.println("Open " + url + " in a browser.");
                }
            }
        }
    }
}
