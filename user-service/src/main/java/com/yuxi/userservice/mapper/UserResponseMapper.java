/*
 * @Date: 2026-02-05 12:59:30
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-09 13:52:35
 * @FilePath: /java/user-service/src/main/java/com/yuxi/userservice/mapper/UserResponseMapper.java
 */
package com.yuxi.userservice.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

import com.yuxi.api.common.Status;
import com.yuxi.userservice.dto.UserResponse;

/**
 * MapStruct mapper for converting between internal and API UserResponse DTOs
 */
@Mapper(componentModel = "spring")
public interface UserResponseMapper {

    UserResponseMapper INSTANCE = Mappers.getMapper(UserResponseMapper.class);
    /**
     * Convert internal UserResponse to API UserResponse with status
     * 
     * @param internal Internal DTO from service layer
     * @param status Status to set in the response
     * @return API UserResponse
     */
    @Mapping(target = "status", expression = "java(status != null ? status : Status.success())")
    com.yuxi.api.user.dto.UserResponse toApiUserResponse(
        UserResponse internal, 
        Status status
    );
}
