package com.jianwei.supervision.service.impl;

import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.service.SystemSettingsService;
import com.jianwei.supervision.vo.settings.SystemSettingsVO;
import com.jianwei.supervision.vo.settings.ThresholdConfigVO;
import org.springframework.stereotype.Service;

@Service
public class SystemSettingsServiceImpl implements SystemSettingsService {
    private final SysUserMapper sysUserMapper;

    public SystemSettingsServiceImpl(SysUserMapper sysUserMapper) {
        this.sysUserMapper = sysUserMapper;
    }

    @Override
    public SystemSettingsVO detail(Long operatorId) {
        SysUser user = sysUserMapper.selectById(operatorId);
        SystemSettingsVO vo = new SystemSettingsVO();
        vo.setName(user == null ? "" : user.getRealName());
        vo.setRole("系统安全主任");
        vo.setId("JW-ADMIN-" + String.format("%03d", operatorId));
        vo.setEmail(user == null ? "" : user.getEmail());
        vo.setPhone(user == null ? "" : user.getPhone());
        vo.setJoinDate(user == null || user.getCreateTime() == null ? "-" : user.getCreateTime().toString().replace('T', ' '));
        vo.setEnterprise("极智视觉 AI 科技有限公司");
        vo.setLastLogin(user == null || user.getLastLoginTime() == null ? "-" : user.getLastLoginTime().toString().replace('T', ' '));
        vo.setAvatar(user == null ? null : user.getAvatarUrl());
        vo.setThresholds(defaultThresholds());
        return vo;
    }

    @Override
    public void save(SystemSettingsVO request, Long operatorId) {
        SysUser user = sysUserMapper.selectById(operatorId);
        if (user != null) {
            user.setRealName(request.getName());
            user.setEmail(request.getEmail());
            user.setPhone(request.getPhone());
            user.setAvatarUrl(request.getAvatar());
            sysUserMapper.updateById(user);
        }
    }

    private ThresholdConfigVO defaultThresholds() {
        ThresholdConfigVO vo = new ThresholdConfigVO();
        vo.setEyeClosureWarning(1.5); vo.setEyeClosureFatigue(2.5); vo.setBlinkNormalMin(5); vo.setBlinkNormalMax(15);
        vo.setPerclosNormal(2.8); vo.setPerclosWarning(10.0); vo.setPerclosFatigue(30.0); vo.setYawnFatigue(2); vo.setYawnSevere(5);
        vo.setNodPitchDiff(15); vo.setNodDuration(0.5); vo.setNodFrequency(3); vo.setHeadForwardPitchDiff(25); vo.setHeadForwardDuration(1.0);
        vo.setTiltRollDiff(12); vo.setTiltDuration(0.5); vo.setDistractionThresholdMild(2.0); vo.setDistractionThresholdSevere(5.0);
        vo.setEmotionDurationThreshold(10); vo.setEnableFatigueRecognition(true); vo.setEnableEmotionRecognition(true); vo.setEnableBehaviorRecognition(true); vo.setCalibrationPeriod(30);
        return vo;
    }
}
