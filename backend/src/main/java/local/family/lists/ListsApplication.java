package local.family.lists;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
public class ListsApplication {

	/** Starts the Lists Spring Boot application. */
	public static void main(String[] args) {
		if (args.length > 0 && args[0].equals("accounts")) {
			try (ConfigurableApplicationContext context = new SpringApplicationBuilder(ListsApplication.class)
				.web(WebApplicationType.NONE)
				.run(args)) {

				AccountCommand.run(context.getBean(AccountService.class), args);
			}

			return;
		}

		SpringApplication.run(ListsApplication.class, args);
	}

}
