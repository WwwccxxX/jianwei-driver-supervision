package com.jianwei.supervision.vo.driver;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DriverDocumentVO {
    private String name;
    private Boolean uploaded;
    private String fileUrl;
}
