package com.yuxi.userservice.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import com.yuxi.userservice.dto.CreateUserRequest;

@Mapper(componentModel = "spring")
public interface CreateUserRequestMapper {
    // Instance for manual mapping
    CreateUserRequestMapper INSTANCE = Mappers.getMapper(CreateUserRequestMapper.class);


    CreateUserRequest toInternalCreateUserRequest(
        com.yuxi.api.user.dto.CreateUserRequest apiRequest
    );
}
