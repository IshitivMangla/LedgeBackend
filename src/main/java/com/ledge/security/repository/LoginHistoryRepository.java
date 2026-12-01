package com.ledge.security.repository;

import com.ledge.security.domain.LoginHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoginHistoryRepository extends JpaRepository<LoginHistory, Long> {
    List<LoginHistory> findTop50ByUserIdOrderByCreatedAtDesc(Long userId);
}
