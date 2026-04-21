package org.paybridge.dto.response;

import lombok.Builder;
import lombok.Getter;
import org.paybridge.domain.User;

@Getter
@Builder
public class UserResponse {

    private Long userId;
    private String email;
    private String name;
    private boolean active;

    public static UserResponse from(User user) {
        return UserResponse.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .name(user.getName())
                .active(user.isActive())
                .build();
    }
}
