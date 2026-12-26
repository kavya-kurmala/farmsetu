package com.farmsetu.repository;

import com.farmsetu.entity.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> {

    List<ContactMessage> findTop100ByOrderByCreatedAtDesc();
}
