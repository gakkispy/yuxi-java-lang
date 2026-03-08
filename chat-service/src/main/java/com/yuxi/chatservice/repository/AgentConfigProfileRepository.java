package com.yuxi.chatservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.chatservice.entity.AgentConfigProfile;

@Repository
public interface AgentConfigProfileRepository extends JpaRepository<AgentConfigProfile, Long> {

    List<AgentConfigProfile> findByUserIdAndAgentIdOrderByCreatedAtDesc(Integer userId, String agentId);

    Optional<AgentConfigProfile> findByIdAndUserIdAndAgentId(Long id, Integer userId, String agentId);

    Optional<AgentConfigProfile> findByUserIdAndAgentIdAndIsDefaultTrue(Integer userId, String agentId);
}
