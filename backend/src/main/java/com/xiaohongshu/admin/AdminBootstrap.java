package com.xiaohongshu.admin;

import com.xiaohongshu.user.entity.User;
import com.xiaohongshu.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {
    private final UserService users;
    private final PasswordEncoder passwords;

    @Value("${ADMIN_USERNAME:admin}")
    private String username;

    @Value("${ADMIN_PASSWORD}")
    private String password;

    @Override
    public void run(ApplicationArguments args) {
        User existing = users.getByUsername(username);
        if (existing != null) {
            // 不能把同名注册用户直接提升为管理员，也不能在重启时重置已有密码。
            if (!"ADMIN".equals(existing.getRole())) {
                throw new IllegalStateException("管理员用户名已被普通账号占用，请修改 ADMIN_USERNAME");
            }
            return;
        }
        if (username.isBlank() || username.length() > 20 || !username.equals(username.strip())
                || password.isBlank() || password.length() < 8 || password.length() > 20) {
            throw new IllegalStateException("管理员用户名最长20位，初始密码应为8至20位");
        }
        User admin = new User();
        admin.setRole("ADMIN");
        admin.setUsername(username);
        admin.setNickname("社区管理员");
        admin.setPassword(passwords.encode(password));
        admin.setStatus(1);
        users.save(admin);
    }
}
