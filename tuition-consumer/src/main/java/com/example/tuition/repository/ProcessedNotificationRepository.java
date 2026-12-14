package com.example.tuition.repository;

import com.example.tuition.entity.ProcessedNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedNotificationRepository extends JpaRepository<ProcessedNotification, String> {
}

