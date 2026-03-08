package com.yuxi.chatservice.dto.agent;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Chat service local request DTO for getting agent info.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetAgentInfoRequestDto {

    @NotBlank(message = "agentId cannot be blank")
    private String agentId;
}
