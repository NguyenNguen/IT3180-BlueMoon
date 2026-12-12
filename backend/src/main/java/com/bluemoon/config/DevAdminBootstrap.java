package com.bluemoon.config;

import com.bluemoon.dto.account.AccountRole;
import com.bluemoon.entity.User;
import com.bluemoon.repository.UserRepository;
import com.bluemoon.util.BcryptPasswordLength;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("dev-bootstrap")
@RequiredArgsConstructor
public class DevAdminBootstrap implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Environment environment;

    @Override
    public void run(ApplicationArguments args) {
        if (users.existsByRole(AccountRole.ADMIN.name())) {
            return;
        }
        String username = environment.getProperty("BLUEMOON_DEV_ADMIN_USERNAME", "");
        String password = environment.getProperty("BLUEMOON_DEV_ADMIN_PASSWORD", "");
        if (username.isBlank() || username.length() > 50 || password.isBlank()
                || BcryptPasswordLength.exceedsLimit(password)) {
            throw new IllegalStateException("Cần cung cấp thông tin hợp lệ để tạo quản trị viên dev.");
        }
        users.save(User.builder().username(username).fullName("Quản trị môi trường dev")
                .passwordHash(encoder.encode(password)).role(AccountRole.ADMIN.name()).isActive(true).build());
    }
}
