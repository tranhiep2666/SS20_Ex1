package com.example.ex1.config;

import com.example.ex1.entity.Employee;
import com.example.ex1.entity.Role;
import com.example.ex1.repository.EmployeeRepository;
import com.example.ex1.repository.RoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Configuration
@RequiredArgsConstructor
public class DataInitializationConfig {

    private final PasswordEncoder passwordEncoder;

    @Bean
    public CommandLineRunner initializeData(RoleRepository roleRepository, EmployeeRepository employeeRepository) {
        return args -> {
            // Create roles
            Role adminRole = Role.builder()
                    .roleName("ROLE_ADMIN")
                    .description("Administrator role")
                    .build();

            Role userRole = Role.builder()
                    .roleName("ROLE_USER")
                    .description("User role")
                    .build();

            Role managerRole = Role.builder()
                    .roleName("ROLE_MANAGER")
                    .description("Manager role")
                    .build();

            roleRepository.save(adminRole);
            roleRepository.save(userRole);
            roleRepository.save(managerRole);

            // Create admin employee
            Set<Role> adminRoles = new HashSet<>();
            adminRoles.add(adminRole);

            Employee admin = Employee.builder()
                    .username("admin")
                    .password(passwordEncoder.encode("admin123"))
                    .fullName("Administrator")
                    .active(true)
                    .roles(adminRoles)
                    .build();

            employeeRepository.save(admin);

            // Create user employee
            Set<Role> userRoles = new HashSet<>();
            userRoles.add(userRole);

            Employee user = Employee.builder()
                    .username("user")
                    .password(passwordEncoder.encode("user123"))
                    .fullName("John Doe")
                    .active(true)
                    .roles(userRoles)
                    .build();

            employeeRepository.save(user);

            // Create manager employee
            Set<Role> managerRoles = new HashSet<>();
            managerRoles.add(managerRole);
            managerRoles.add(userRole);

            Employee manager = Employee.builder()
                    .username("manager")
                    .password(passwordEncoder.encode("manager123"))
                    .fullName("Jane Smith")
                    .active(true)
                    .roles(managerRoles)
                    .build();

            employeeRepository.save(manager);
        };
    }
}

