package org.example.testai;

import org.example.testai.JoinaiController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class TestAiApplicationTests {

    @Autowired
    private JoinaiController controller;

    @Test
    void contextLoads() {
        assertThat(controller).isNotNull();
    }
}
