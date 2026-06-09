package com.example.ex1.repository;

import com.example.ex1.entity.Token;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TokenRepository extends JpaRepository<Token, Long> {
    Optional<Token> findByTokenValue(String tokenValue);

    @Query("SELECT t FROM Token t WHERE t.employee.id = :employeeId AND t.revoked = false AND t.expired = false")
    List<Token> findActiveTokensByEmployeeId(Long employeeId);

    @Query("SELECT t FROM Token t WHERE t.employee.id = :employeeId")
    List<Token> findAllTokensByEmployeeId(Long employeeId);
}

