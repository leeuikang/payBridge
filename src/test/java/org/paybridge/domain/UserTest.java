package org.paybridge.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserTest {

    @Test
    void 생성된_사용자는_활성_상태다() {
        // Arrange
        User user = User.builder()
                .email("test@example.com")
                .name("홍길동")
                .password("encodedPassword")
                .build();

        // Act & Assert
        assertThat(user.isActive()).isTrue();
    }

    @Test
    void deactivate_호출하면_비활성_상태가_된다() {
        // Arrange
        User user = User.builder()
                .email("test@example.com")
                .name("홍길동")
                .password("encodedPassword")
                .build();

        // Act
        user.deactivate();

        // Assert
        assertThat(user.isActive()).isFalse();
    }
}
