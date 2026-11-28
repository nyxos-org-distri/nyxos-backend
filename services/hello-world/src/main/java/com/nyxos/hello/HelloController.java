package com.nyxos.hello;

import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/hello")
public class HelloController {

  public record HelloResponse(String service, String status, Instant timestamp) {}

  @GetMapping
  public HelloResponse hello() {
    return new HelloResponse("nyxos-hello-world", "UP", Instant.now());
  }
}
