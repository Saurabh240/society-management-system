package com.gstech.saas.platform.demo.repository;

import com.gstech.saas.platform.demo.model.DemoRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DemoRequestRepository extends JpaRepository<DemoRequest, Long> {
    List<DemoRequest> findAllByOrderByCreatedAtDesc();
}
