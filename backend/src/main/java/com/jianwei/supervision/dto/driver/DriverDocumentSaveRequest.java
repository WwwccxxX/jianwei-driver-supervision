package com.jianwei.supervision.dto.driver;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DriverDocumentSaveRequest {
    @NotNull(message = "驾驶员ID不能为空")
    private Long driverId;
    @NotBlank(message = "材料类型不能为空")
    private String docType;
    @NotBlank(message = "材料名称不能为空")
    private String docName;
    private String fileUrl;
    private Integer uploadStatus;
    private String expireDate;
    private String remark;
}
