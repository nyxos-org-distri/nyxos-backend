package com.nyxos.hello;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HelloControllerTest {

  @Test
  void shouldReturnUpStatus() {
    HelloController controller = new HelloController();
    HelloController.HelloResponse response = controller.hello();

    assertThat(response.service()).isEqualTo("nyxos-hello-world");
    assertThat(response.status()).isEqualTo("UP");
    assertThat(response.timestamp()).isNotNull();
  }
}
