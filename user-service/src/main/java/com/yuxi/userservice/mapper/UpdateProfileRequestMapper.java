/*
 * @Date: 2026-02-05 14:14:23
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-09 13:51:08
 * @FilePath: /java/user-service/src/main/java/com/yuxi/userservice/mapper/UpdateProfileRequestMapper.java
 */
package com.yuxi.userservice.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import com.yuxi.userservice.dto.UpdateProfileRequest;

@Mapper(componentModel = "spring")
public interface UpdateProfileRequestMapper {

    UpdateProfileRequestMapper INSTANCE = Mappers.getMapper(UpdateProfileRequestMapper.class);

    UpdateProfileRequest toInternalUpdateProfileRequest(
        com.yuxi.api.user.dto.UpdateProfileRequest apiRequest
    );
}
