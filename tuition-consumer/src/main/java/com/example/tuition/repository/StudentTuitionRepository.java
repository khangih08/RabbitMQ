package com.example.tuition.repository;

import com.example.tuition.entity.StudentTuition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentTuitionRepository extends JpaRepository<StudentTuition, String> {
}

