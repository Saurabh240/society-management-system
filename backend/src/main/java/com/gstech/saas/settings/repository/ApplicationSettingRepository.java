package com.gstech.saas.settings.repository;

import com.gstech.saas.settings.model.ApplicationSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ApplicationSettingRepository extends JpaRepository<ApplicationSetting, Long> {

    List<ApplicationSetting> findByTenantIdAndCategory(Long tenantId, String category);
}
