package com.devsaif.task.management.dto.request;


import jakarta.validation.constraints.NotNull;

public record TransferOwnerShipRequest(

        @NotNull(message = "The id of the new owner is required")
        Long userId
) {
}
