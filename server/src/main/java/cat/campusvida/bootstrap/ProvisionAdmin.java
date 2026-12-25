package cat.campusvida.bootstrap;

import cat.campusvida.application.AdminProvisioningService;
import cat.campusvida.configuration.PasswordConfiguration;
import cat.campusvida.domain.User;
import cat.campusvida.persistence.UserRepository;
import org.springframework.boot.Banner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import java.io.Console;
import java.nio.CharBuffer;
import java.util.Arrays;

public final class ProvisionAdmin {
    private ProvisionAdmin() { }

    public static void main(String[] args) {
        Console console = System.console();
        if (args.length != 0 || console == null) {
            System.err.println("Run from an interactive terminal without arguments. Credentials are prompted, not passed on the command line.");
            System.exit(2);
            return;
        }
        String email = console.readLine("Administrator email: ");
        char[] password = console.readPassword("Password (8+ characters, at most 72 UTF-8 bytes): ");
        char[] confirmation = console.readPassword("Repeat password: ");
        int result = 0;
        try {
            if (password == null || confirmation == null || !Arrays.equals(password, confirmation)) {
                console.printf("Passwords do not match.%n");
                result = 2;
            } else {
                var application = new SpringApplication(ProvisioningConfiguration.class);
                application.setWebApplicationType(WebApplicationType.NONE);
                application.setAdditionalProfiles("provision-admin");
                application.setBannerMode(Banner.Mode.OFF);
                application.setLogStartupInfo(false);
                try (var context = application.run()) {
                    var id = context.getBean(AdminProvisioningService.class).provision(email, CharBuffer.wrap(password));
                    console.printf("Initial administrator created: %s%n", id);
                }
            }
        } catch (Exception exception) {
            // Do not print commands, credentials, rejected values or database diagnostics.
            console.printf("Administrator not created. Check the database, password policy, email and whether an administrator already exists.%n");
            result = 2;
        } finally {
            if (password != null) Arrays.fill(password, '\0');
            if (confirmation != null) Arrays.fill(confirmation, '\0');
        }
        System.exit(result);
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("provision-admin")
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = User.class)
    @EnableJpaRepositories(basePackageClasses = UserRepository.class)
    @Import({AdminProvisioningService.class, PasswordConfiguration.class})
    public static class ProvisioningConfiguration { }
}
