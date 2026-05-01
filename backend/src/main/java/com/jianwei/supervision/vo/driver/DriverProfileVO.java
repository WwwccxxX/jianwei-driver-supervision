package com.jianwei.supervision.vo.driver;

import lombok.Data;

import java.util.List;

@Data
public class DriverProfileVO {
    private Long id;
    private String name;
    private String employeeId;
    private String avatar;
    private String phone;
    private String email;
    private String entryDate;
    private Boolean isOnline;
    private String vehiclePlate;
    private List<String> tags;
    private String password;
    private String licenseType;
    private String lastLogin;
    private Integer totalTrips;
    private Integer totalViolations;
    private String gender;
    private Integer age;
    private String address;
    private String safetyProfileStatus;
    private List<DriverViolationVO> violations;
    private List<DriverDocumentVO> docs;
    private List<String> monthlyReports;
}
