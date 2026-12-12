package com.nyxos.venueevents;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VenueEventsApplication {
  public static void main(String[] args) {
    SpringApplication.run(VenueEventsApplication.class, args);
  }
}