package com.amulya.loaneligibilitysystem.repository;

// RefreshTokenRepository
import com.amulya.loaneligibilitysystem.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

// RefreshTokenRepository
import com.amulya.loaneligibilitysystem.entity.RefreshToken;
import com.amulya.loaneligibilitysystem.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByToken(String token);
    void deleteByUser(User user);
}