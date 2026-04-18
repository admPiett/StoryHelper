package com.storyhelper.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LocationRequest {

    @NotBlank(message = "Name is required")
    @Size(max = 255, message = "Name must be at most 255 characters")
    private String name;

    @Size(max = 2000, message = "Description must be at most 2000 characters")
    private String description;

    @NotBlank(message = "Type is required")
    private String type;

    private List<Long> seriesIds;

    private List<Long> bookIds;

    @AssertTrue(message = "Type must be one of the supported location types")
    public boolean isTypeValid() {
        if (type == null) {
            return false;
        }
        return List.of("Inn", "House", "Building", "Farm", "Town", "City", "Region", "Country", "Island", "Mountain", "Landmass")
                .contains(type);
    }
}
