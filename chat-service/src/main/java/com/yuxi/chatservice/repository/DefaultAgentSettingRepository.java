package com.yuxi.chatservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.yuxi.chatservice.entity.DefaultAgentSetting;

@Repository
public interface DefaultAgentSettingRepository extends JpaRepository<DefaultAgentSetting, String> {
}
