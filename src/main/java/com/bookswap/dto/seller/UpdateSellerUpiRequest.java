package com.bookswap.dto.seller;

import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.URL;

@Data
public class UpdateSellerUpiRequest {

    @Pattern(regexp = "^[a-zA-Z0-9._-]{2,}@[a-zA-Z]{2,}$", message = "upiId must be a valid UPI address")
    private String upiId;

    @URL(message = "upiQrImageUrl must be a valid URL")
    private String upiQrImageUrl;
}
