package com.domain.risenoveltoonback.model.joinLogin;

import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter 
@ToString
public class DuplicateCheckDto {
    private String checkData;
    private String title;
    private String userId;
}
