package com.dyc.ooc.domain;

import com.dyc.ooc.domain.dto.LoginRequest;
import com.dyc.ooc.domain.pojo.TUser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 防止密码再次通过 Lombok toString 进入日志。
 * 两个类都加了 @ToString.Exclude，这里锁住行为。
 */
class PasswordToStringTest {

    private static final String SECRET = "LeakTest123";

    @Test
    void userToStringDoesNotContainPassword() {
        TUser user = new TUser();
        user.setUserId("2024000");
        user.setUsername("tester");
        user.setPassword(SECRET);
        assertFalse(user.toString().contains(SECRET), "TUser.toString 不应包含密码");
    }

    @Test
    void loginRequestToStringDoesNotContainPassword() {
        LoginRequest request = new LoginRequest();
        request.setUserId("2024000");
        request.setPassword(SECRET);
        assertFalse(request.toString().contains(SECRET), "LoginRequest.toString 不应包含密码");
    }
}