package ink.kindler.metasearch;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.servers.Server;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableSchedulerLock(defaultLockAtMostFor = "24h")
@OpenAPIDefinition(servers = {@Server(url = "/")})
public class MetasearchApplication {

	public static void main(String[] args) {
		SpringApplication.run(MetasearchApplication.class, args);
	}

}
