package com.jianwei.supervision.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.jianwei.supervision.common.PageResponse;
import com.jianwei.supervision.dto.user.UserAuditQueryRequest;
import com.jianwei.supervision.entity.DriverProfile;
import com.jianwei.supervision.entity.SysUser;
import com.jianwei.supervision.mapper.DriverProfileMapper;
import com.jianwei.supervision.mapper.SysUserMapper;
import com.jianwei.supervision.service.UserAuditService;
import com.jianwei.supervision.vo.user.UserAuditItemVO;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class UserAuditServiceImpl implements UserAuditService {
    private final SysUserMapper sysUserMapper;
    private final DriverProfileMapper driverProfileMapper;

    public UserAuditServiceImpl(SysUserMapper sysUserMapper, DriverProfileMapper driverProfileMapper) {
        this.sysUserMapper = sysUserMapper;
        this.driverProfileMapper = driverProfileMapper;
    }

    @Override
    public PageResponse<UserAuditItemVO> page(UserAuditQueryRequest request, Long operatorId) {
        List<UserAuditItemVO> all = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                        .eq(SysUser::getDeleted, 0)
                        .in(SysUser::getRole, 2, 3)
                        .orderByAsc(SysUser::getRole)
                        .orderByDesc(SysUser::getId))
                .stream()
                .map(this::toVO)
                .filter(item -> match(item, request))
                .toList();
        int from = (int) Math.min((request.getPage() - 1) * request.getPageSize(), all.size());
        int to = (int) Math.min(from + request.getPageSize(), all.size());
        return new PageResponse<>(all.subList(from, to), (long) all.size(), request.getPage(), request.getPageSize());
    }

    private UserAuditItemVO toVO(SysUser user) {
        UserAuditItemVO vo = new UserAuditItemVO();
        vo.setId(user.getId());
        vo.setCode("SYS-" + (100 + user.getId()));
        vo.setName(user.getRealName());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setType(Integer.valueOf(2).equals(user.getRole()) ? "admin" : "driver");
        vo.setStatus(Integer.valueOf(1).equals(user.getStatus()) ? "active" : "disabled");
        vo.setRegion(resolveRegion(user));
        vo.setCompany(resolveCompany(user));
        vo.setPoints(Integer.valueOf(2).equals(user.getRole()) ? 1200 : 800);
        vo.setLastActive(resolveLastActive(user));
        vo.setJoinDate(user.getCreateTime() == null ? "-" : user.getCreateTime().toLocalDate().toString());
        vo.setIsOnline(Integer.valueOf(1).equals(user.getIsOnline()));
        return vo;
    }

    private boolean match(UserAuditItemVO item, UserAuditQueryRequest request) {
        boolean keyword = request.getKeyword() == null || request.getKeyword().isBlank() || item.getName().contains(request.getKeyword()) || item.getPhone().contains(request.getKeyword());
        boolean company = request.getCompany() == null || request.getCompany().isBlank() || "all".equals(request.getCompany()) || item.getCompany().contains(request.getCompany());
        boolean role = request.getRole() == null || request.getRole().isBlank() || "all".equals(request.getRole()) || request.getRole().equals(item.getType());
        boolean status = request.getStatus() == null || request.getStatus().isBlank() || "all".equals(request.getStatus()) || request.getStatus().equals(item.getStatus());
        return keyword && company && role && status;
    }

    private String resolveRegion(SysUser user) {
        if (Integer.valueOf(2).equals(user.getRole())) {
            return "全国";
        }
        DriverProfile profile = driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>()
                .eq(DriverProfile::getUserId, user.getId())
                .eq(DriverProfile::getDeleted, 0)
                .last("limit 1"));
        if (profile == null || profile.getAddress() == null || profile.getAddress().isBlank()) {
            return "未填写";
        }
        String address = profile.getAddress();
        return address.length() <= 6 ? address : address.substring(0, Math.min(6, address.length()));
    }

    private String resolveCompany(SysUser user) {
        if (Integer.valueOf(2).equals(user.getRole())) {
            if (user.getEmail() == null) return "未填写企业";


            return "管理控制台";
        }
        DriverProfile profile = driverProfileMapper.selectOne(new LambdaQueryWrapper<DriverProfile>()
                .eq(DriverProfile::getUserId, user.getId())
                .eq(DriverProfile::getDeleted, 0)
                .last("limit 1"));
        if (profile == null || profile.getCreatedBy() == null) {
            return "未填写企业";
        }
        SysUser creator = sysUserMapper.selectById(profile.getCreatedBy());
        if (creator == null || creator.getEmail() == null) {
            return "未填写企业";
        }


        return creator.getRealName() == null ? "管理控制台" : creator.getRealName();
    }

    private String resolveLastActive(SysUser user) {
        if (Integer.valueOf(1).equals(user.getIsOnline())) {
            return "刚刚";
        }
        if (user.getLastLoginTime() == null) {
            return "从未登录";
        }
        long minutes = Math.max(1, Duration.between(user.getLastLoginTime(), LocalDateTime.now()).toMinutes());
        if (minutes < 60) {
            return minutes + "分钟前";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return hours + "小时前";
        }
        return (hours / 24) + "天前";
    }

    @Override
    public void updateStatus(Long id, Integer status, Long operatorId) {
        SysUser user = sysUserMapper.selectById(id);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())) {
            throw new IllegalArgumentException("用户不存在");
        }
        user.setStatus(status);
        sysUserMapper.updateById(user);
    }
}
