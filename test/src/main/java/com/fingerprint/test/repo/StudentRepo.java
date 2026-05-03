package com.fingerprint.test.repo;

import com.fingerprint.test.entity.Student;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudentRepo extends JpaRepository <Student , Long> {
}
