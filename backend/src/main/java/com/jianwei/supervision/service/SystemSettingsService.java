package com.jianwei.supervision.service;

import com.jianwei.supervision.vo.settings.SystemSettingsVO;

public interface SystemSettingsService {
    SystemSettingsVO detail(Long operatorId);
    void save(SystemSettingsVO request, Long operatorId);
}
