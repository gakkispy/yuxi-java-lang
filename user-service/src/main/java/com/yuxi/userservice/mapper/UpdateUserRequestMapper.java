/*
 * @Date: 2026-02-05 13:53:51
 * @LastEditors: gakkispy && yaosenjun@live.cn
 * @LastEditTime: 2026-02-09 13:51:38
 * @FilePath: /java/user-service/src/main/java/com/yuxi/userservice/mapper/UpdateUserRequestMapper.java
 */
package com.yuxi.userservice.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import com.yuxi.userservice.dto.UpdateUserRequest;

@Mapper(componentModel = "spring")
public interface UpdateUserRequestMapper {

    UpdateUserRequestMapper INSTANCE = Mappers.getMapper(UpdateUserRequestMapper.class);

    UpdateUserRequest toInternalUpdateUserRequest(
        com.yuxi.api.user.dto.UpdateUserRequest apiRequest
    );
}
