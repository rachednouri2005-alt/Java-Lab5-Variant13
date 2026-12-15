package org.touragency.web.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import org.touragency.model.Option;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
public class CreateSubscriptionRequest {
    private String email;
    private String phone;
    private String ownerName;
    private String type;
    private String planName;
    private double basePrice;
    private int licensesCount;
    private List<Option> options = new ArrayList<>();
}