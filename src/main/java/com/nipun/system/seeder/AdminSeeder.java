package com.nipun.system.seeder;

import com.nipun.system.user.Role;
import com.nipun.system.user.UserService;
import com.nipun.system.user.dtos.RegisterUserRequest;
import com.nipun.system.user.exceptions.UserNotFoundException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.logging.Level;
import java.util.logging.Logger;

@RequiredArgsConstructor
@Component
public class AdminSeeder {

    @Value("${security.admin.email}")
    private String email;
    @Value("${security.admin.password}")
    private String password;

    private final UserService userService;
    private static final Logger logger = Logger.getLogger(AdminSeeder.class.getName());

    @PostConstruct
    public void init(){
        try {
            var user = userService.findUser(email);
            if(user != null)
                logger.log(Level.INFO, "Database seeding: admin user already exists, skipping admin seed.");
        } catch (UserNotFoundException e) {
            logger.log(Level.INFO, "Database seeding: admin user not present, initializing default admin account.");
            userService.registerUser(
                    new RegisterUserRequest("ADMIN", "", "admin", email, password),
                    Role.ADMIN
            );
        }
    }
}
