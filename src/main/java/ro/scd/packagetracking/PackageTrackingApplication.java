package ro.scd.packagetracking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PackageTrackingApplication {

    public static void main(String[] args) {
        SpringApplication.run(PackageTrackingApplication.class, args);
    }
}
